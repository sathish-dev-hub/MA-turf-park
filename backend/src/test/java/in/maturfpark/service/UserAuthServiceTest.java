package in.maturfpark.service;

import in.maturfpark.domain.entity.User;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.domain.repository.UserRepository;
import in.maturfpark.dto.request.ForgotPasswordRequest;
import in.maturfpark.dto.request.RegisterRequest;
import in.maturfpark.dto.request.ResetPasswordRequest;
import in.maturfpark.dto.request.UserLoginRequest;
import in.maturfpark.dto.request.VerifyOtpRequest;
import in.maturfpark.dto.response.AuthResponse;
import in.maturfpark.dto.response.OtpChallengeResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.JwtTokenProvider;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("UserAuthService")
class UserAuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private OtpService otpService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider tokenProvider;

    private UserAuthService userAuthService;

    @BeforeEach
    void setUp() {
        userAuthService = new UserAuthService(userRepository, otpService, passwordEncoder, tokenProvider);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$hash");
        when(otpService.ttlSeconds()).thenReturn(300L);
        when(otpService.resendCooldownSeconds()).thenReturn(60L);
        when(tokenProvider.generateUserToken(anyLong(), anyString(), anyString())).thenReturn("jwt-token");
        when(tokenProvider.expirationSeconds()).thenReturn(3600L);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static OtpService.OtpVerifyResult success() {
        return new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.SUCCESS, 0);
    }

    @Nested
    @DisplayName("register")
    class Register {

        @Test
        @DisplayName("creates a new unverified account and dispatches a registration OTP")
        void registersNewUser() {
            when(userRepository.findByMobileNumber(TestFixtures.VALID_MOBILE)).thenReturn(Optional.empty());
            RegisterRequest request = TestFixtures.registerRequest();

            OtpChallengeResponse response = userAuthService.register(request);

            assertThat(response.purpose()).isEqualTo(OtpPurpose.REGISTRATION);
            verify(userRepository).save(any(User.class));
            verify(otpService).generateAndSend(TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION);
        }

        @Test
        @DisplayName("rejects re-registration of an already-verified mobile")
        void rejectsVerifiedDuplicate() {
            User existing = TestFixtures.user().mobileVerified(true).build();
            when(userRepository.findByMobileNumber(TestFixtures.VALID_MOBILE)).thenReturn(Optional.of(existing));

            assertThatThrownBy(() -> userAuthService.register(TestFixtures.registerRequest()))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.MOBILE_ALREADY_EXISTS);
            verify(otpService, never()).generateAndSend(anyString(), any());
        }

        @Test
        @DisplayName("treats an unverified existing account as an in-progress signup and re-sends OTP")
        void refreshesUnverifiedAccount() {
            User existing = TestFixtures.user().mobileVerified(false).build();
            when(userRepository.findByMobileNumber(TestFixtures.VALID_MOBILE)).thenReturn(Optional.of(existing));

            userAuthService.register(TestFixtures.registerRequest());

            verify(userRepository).save(existing);
            verify(otpService).generateAndSend(TestFixtures.VALID_MOBILE, OtpPurpose.REGISTRATION);
        }
    }

    @Nested
    @DisplayName("verifyRegistrationOtp")
    class VerifyRegistrationOtp {

        @Test
        @DisplayName("verifies OTP, marks the mobile verified and auto-logs-in")
        void verifiesAndLogsIn() {
            User user = TestFixtures.user().mobileVerified(false).build();
            when(userRepository.findByMobileNumber(TestFixtures.VALID_MOBILE)).thenReturn(Optional.of(user));
            when(otpService.verify(anyString(), eq(OtpPurpose.REGISTRATION), anyString())).thenReturn(success());

            AuthResponse response = userAuthService.verifyRegistrationOtp(
                    new VerifyOtpRequest(TestFixtures.VALID_MOBILE, "123456"));

            assertThat(response.accessToken()).isEqualTo("jwt-token");
            assertThat(user.getMobileVerified()).isTrue();
        }

        @Test
        @DisplayName("throws USER_NOT_FOUND for an unknown mobile")
        void throwsWhenUserMissing() {
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userAuthService.verifyRegistrationOtp(
                    new VerifyOtpRequest(TestFixtures.VALID_MOBILE, "123456")))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.USER_NOT_FOUND);
        }

        @Test
        @DisplayName("throws MOBILE_ALREADY_VERIFIED when already verified")
        void throwsWhenAlreadyVerified() {
            User user = TestFixtures.user().mobileVerified(true).build();
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.of(user));

            assertThatThrownBy(() -> userAuthService.verifyRegistrationOtp(
                    new VerifyOtpRequest(TestFixtures.VALID_MOBILE, "123456")))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.MOBILE_ALREADY_VERIFIED);
        }

        @Test
        @DisplayName("propagates OTP_INVALID from a failed verification")
        void propagatesInvalidOtp() {
            User user = TestFixtures.user().mobileVerified(false).build();
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.of(user));
            when(otpService.verify(anyString(), any(), anyString()))
                    .thenReturn(new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.INVALID, 2));

            assertThatThrownBy(() -> userAuthService.verifyRegistrationOtp(
                    new VerifyOtpRequest(TestFixtures.VALID_MOBILE, "000000")))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.OTP_INVALID);
        }
    }

    @Nested
    @DisplayName("login")
    class Login {

        @Test
        @DisplayName("issues a token for a verified, active user with correct credentials")
        void loginSucceeds() {
            User user = TestFixtures.user().build();
            when(userRepository.findByMobileNumber(TestFixtures.VALID_MOBILE)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(eq(TestFixtures.VALID_PASSWORD), anyString())).thenReturn(true);

            AuthResponse response = userAuthService.login(TestFixtures.userLoginRequest());

            assertThat(response.accessToken()).isEqualTo("jwt-token");
            assertThat(user.getLastLoginAt()).isNotNull();
        }

        @Test
        @DisplayName("rejects a wrong password with UNAUTHORIZED")
        void loginRejectsWrongPassword() {
            User user = TestFixtures.user().build();
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);

            assertThatThrownBy(() -> userAuthService.login(TestFixtures.userLoginRequest()))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.UNAUTHORIZED);
        }

        @Test
        @DisplayName("rejects an unverified mobile with MOBILE_NOT_VERIFIED")
        void loginRejectsUnverified() {
            User user = TestFixtures.user().mobileVerified(false).build();
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.of(user));
            when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

            assertThatThrownBy(() -> userAuthService.login(TestFixtures.userLoginRequest()))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.MOBILE_NOT_VERIFIED);
        }

        @Test
        @DisplayName("rejects an unknown mobile with UNAUTHORIZED (no user enumeration)")
        void loginRejectsUnknownMobile() {
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userAuthService.login(TestFixtures.userLoginRequest()))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.UNAUTHORIZED);
        }
    }

    @Nested
    @DisplayName("forgot / reset password")
    class PasswordReset {

        @Test
        @DisplayName("forgotPassword sends a reset OTP for a known active user")
        void forgotPasswordSendsOtp() {
            when(userRepository.findByMobileNumber(TestFixtures.VALID_MOBILE))
                    .thenReturn(Optional.of(TestFixtures.user().build()));

            userAuthService.forgotPassword(new ForgotPasswordRequest(TestFixtures.VALID_MOBILE));

            verify(otpService).generateAndSend(TestFixtures.VALID_MOBILE, OtpPurpose.PASSWORD_RESET);
        }

        @Test
        @DisplayName("forgotPassword stays silent for an unknown mobile (anti-enumeration)")
        void forgotPasswordSilentForUnknown() {
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.empty());

            OtpChallengeResponse response = userAuthService.forgotPassword(
                    new ForgotPasswordRequest(TestFixtures.VALID_MOBILE));

            assertThat(response.purpose()).isEqualTo(OtpPurpose.PASSWORD_RESET);
            verify(otpService, never()).generateAndSend(anyString(), any());
        }

        @Test
        @DisplayName("resetPassword updates the hash after a valid OTP")
        void resetPasswordUpdatesHash() {
            User user = TestFixtures.user().build();
            when(otpService.verify(anyString(), eq(OtpPurpose.PASSWORD_RESET), anyString())).thenReturn(success());
            when(userRepository.findByMobileNumber(anyString())).thenReturn(Optional.of(user));

            userAuthService.resetPassword(new ResetPasswordRequest(
                    TestFixtures.VALID_MOBILE, "123456", "NewPassword@1"));

            verify(passwordEncoder).encode("NewPassword@1");
            assertThat(user.getPasswordHash()).isEqualTo("$2a$10$hash");
        }

        @Test
        @DisplayName("resetPassword propagates an invalid OTP and never touches the password")
        void resetPasswordRejectsInvalidOtp() {
            when(otpService.verify(anyString(), any(), anyString()))
                    .thenReturn(new OtpService.OtpVerifyResult(OtpService.OtpVerifyStatus.EXPIRED, 0));

            assertThatThrownBy(() -> userAuthService.resetPassword(new ResetPasswordRequest(
                    TestFixtures.VALID_MOBILE, "123456", "NewPassword@1")))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.OTP_EXPIRED);
            verify(userRepository, never()).findByMobileNumber(anyString());
        }
    }
}
