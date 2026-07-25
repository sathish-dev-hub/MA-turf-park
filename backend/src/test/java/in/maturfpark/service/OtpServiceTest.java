package in.maturfpark.service;

import in.maturfpark.config.OtpProperties;
import in.maturfpark.domain.entity.OtpVerification;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("OtpService")
class OtpServiceTest {

    private static final String CODE = "123456";

    @Mock private in.maturfpark.domain.repository.OtpVerificationRepository otpRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private WhatsAppClient whatsAppClient;

    private OtpService otpService;

    @BeforeEach
    void setUp() {
        // Real OtpProperties (a record) — cleaner than mocking a final record type.
        OtpProperties props = new OtpProperties(6, 300, 3, 60);
        otpService = new OtpService(otpRepository, passwordEncoder, props, whatsAppClient);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$hashedotp");
    }

    @Nested
    @DisplayName("generateAndSend")
    class GenerateAndSend {

        @Test
        @DisplayName("invalidates prior codes, persists a new hashed code and dispatches it")
        void generatesAndDispatches() {
            when(otpRepository.findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.empty());

            otpService.generateAndSend(TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION);

            verify(otpRepository).invalidateActive(TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION);
            verify(otpRepository).save(any(OtpVerification.class));
            verify(whatsAppClient).sendOtp(eq(TestFixtures.VALID_MOBILE), anyString(), eq(OtpPurpose.REGISTRATION));
        }

        @Test
        @DisplayName("never persists the plaintext code (only the bcrypt hash)")
        void persistsOnlyHash() {
            when(otpRepository.findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.empty());
            org.mockito.ArgumentCaptor<OtpVerification> captor =
                    org.mockito.ArgumentCaptor.forClass(OtpVerification.class);

            otpService.generateAndSend(TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION);

            verify(otpRepository).save(captor.capture());
            assertThat(captor.getValue().getOtpCode()).isEqualTo("$2a$10$hashedotp");
            assertThat(captor.getValue().getOtpCode()).doesNotMatch("\\d{6}");
        }

        @Test
        @DisplayName("enforces the resend cool-down when a recent code exists")
        void enforcesCooldown() {
            OtpVerification recent = TestFixtures.otp()
                    .createdAt(OffsetDateTime.now().minusSeconds(10)) // < 60s cooldown
                    .build();
            when(otpRepository.findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.of(recent));

            assertThatThrownBy(() -> otpService.generateAndSend(TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.OTP_RESEND_TOO_SOON);
            verify(otpRepository, never()).save(any());
            verify(whatsAppClient, never()).sendOtp(anyString(), anyString(), any());
        }

        @Test
        @DisplayName("allows resend once the cool-down has elapsed")
        void allowsResendAfterCooldown() {
            OtpVerification old = TestFixtures.otp()
                    .createdAt(OffsetDateTime.now().minusSeconds(120)) // > 60s cooldown
                    .build();
            when(otpRepository.findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.of(old));

            otpService.generateAndSend(TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION);

            verify(otpRepository).save(any(OtpVerification.class));
        }
    }

    @Nested
    @DisplayName("verify")
    class Verify {

        @Test
        @DisplayName("returns SUCCESS and marks the code used for a correct code")
        void verifiesCorrectCode() {
            OtpVerification otp = TestFixtures.otp().build();
            when(otpRepository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.of(otp));
            when(passwordEncoder.matches(eq(CODE), anyString())).thenReturn(true);

            OtpService.OtpVerifyResult result = otpService.verify(
                    TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION, CODE);

            assertThat(result.status()).isEqualTo(OtpService.OtpVerifyStatus.SUCCESS);
            assertThat(otp.getUsed()).isTrue();
            verify(otpRepository).save(otp);
        }

        @Test
        @DisplayName("returns NOT_FOUND when there is no active code")
        void notFoundWhenNoActiveCode() {
            when(otpRepository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.empty());

            OtpService.OtpVerifyResult result = otpService.verify(
                    TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION, CODE);

            assertThat(result.status()).isEqualTo(OtpService.OtpVerifyStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("returns EXPIRED and burns the code when past its TTL")
        void expiredCode() {
            OtpVerification otp = TestFixtures.otp()
                    .expiresAt(OffsetDateTime.now().minusMinutes(1))
                    .build();
            when(otpRepository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.of(otp));

            OtpService.OtpVerifyResult result = otpService.verify(
                    TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION, CODE);

            assertThat(result.status()).isEqualTo(OtpService.OtpVerifyStatus.EXPIRED);
            assertThat(otp.getUsed()).isTrue();
        }

        @Test
        @DisplayName("returns INVALID with remaining attempts for a wrong code")
        void wrongCodeDecrementsAttempts() {
            OtpVerification otp = TestFixtures.otp().attempts((short) 0).build();
            when(otpRepository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.of(otp));
            when(passwordEncoder.matches(eq(CODE), anyString())).thenReturn(false);

            OtpService.OtpVerifyResult result = otpService.verify(
                    TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION, CODE);

            assertThat(result.status()).isEqualTo(OtpService.OtpVerifyStatus.INVALID);
            assertThat(result.attemptsRemaining()).isEqualTo(2); // max 3 - 1
            assertThat(otp.getAttempts()).isEqualTo((short) 1);
            assertThat(otp.getUsed()).isFalse();
        }

        @Test
        @DisplayName("returns MAX_ATTEMPTS and burns the code on the final wrong try")
        void wrongCodeExhaustsAttempts() {
            OtpVerification otp = TestFixtures.otp().attempts((short) 2).build();
            when(otpRepository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.of(otp));
            when(passwordEncoder.matches(eq(CODE), anyString())).thenReturn(false);

            OtpService.OtpVerifyResult result = otpService.verify(
                    TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION, CODE);

            assertThat(result.status()).isEqualTo(OtpService.OtpVerifyStatus.MAX_ATTEMPTS);
            assertThat(otp.getUsed()).isTrue();
        }

        @Test
        @DisplayName("returns MAX_ATTEMPTS immediately when the attempt ceiling is already reached")
        void alreadyAtMaxAttempts() {
            OtpVerification otp = TestFixtures.otp().attempts((short) 3).build();
            when(otpRepository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(anyString(), any()))
                    .thenReturn(Optional.of(otp));

            OtpService.OtpVerifyResult result = otpService.verify(
                    TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION, CODE);

            assertThat(result.status()).isEqualTo(OtpService.OtpVerifyStatus.MAX_ATTEMPTS);
            verify(passwordEncoder, never()).matches(anyString(), anyString());
        }
    }

    @Nested
    @DisplayName("ensureSuccess (static result -> exception mapping)")
    class EnsureSuccess {

        @Test
        @DisplayName("SUCCESS does not throw")
        void successPasses() {
            OtpService.ensureSuccess(new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.SUCCESS, 0));
        }

        @Test
        @DisplayName("NOT_FOUND maps to OTP_NOT_FOUND")
        void notFoundMaps() {
            assertThatThrownBy(() -> OtpService.ensureSuccess(
                    new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.NOT_FOUND, 0)))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.OTP_NOT_FOUND);
        }

        @Test
        @DisplayName("EXPIRED maps to OTP_EXPIRED")
        void expiredMaps() {
            assertThatThrownBy(() -> OtpService.ensureSuccess(
                    new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.EXPIRED, 0)))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.OTP_EXPIRED);
        }

        @Test
        @DisplayName("MAX_ATTEMPTS maps to OTP_MAX_ATTEMPTS")
        void maxAttemptsMaps() {
            assertThatThrownBy(() -> OtpService.ensureSuccess(
                    new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.MAX_ATTEMPTS, 0)))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.OTP_MAX_ATTEMPTS);
        }

        @Test
        @DisplayName("INVALID maps to OTP_INVALID and surfaces the remaining attempts")
        void invalidMaps() {
            assertThatThrownBy(() -> OtpService.ensureSuccess(
                    new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.INVALID, 2)))
                    .isInstanceOf(ApiException.class)
                    .hasMessageContaining("2");
        }
    }
}
