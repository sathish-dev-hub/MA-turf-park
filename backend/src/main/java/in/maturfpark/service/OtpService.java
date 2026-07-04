package in.maturfpark.service;

import in.maturfpark.config.OtpProperties;
import in.maturfpark.domain.entity.OtpVerification;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.domain.repository.OtpVerificationRepository;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Issues and verifies WhatsApp OTPs. Enforces the product rules: 6-digit code,
 * 5-minute TTL, max 3 attempts, and a 60-second resend cool-down. Codes are
 * stored only as BCrypt hashes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

    private final OtpVerificationRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpProperties otpProperties;
    private final WhatsAppClient whatsAppClient;

    private final SecureRandom random = new SecureRandom();

    /**
     * Generates a fresh OTP, invalidates prior ones, and dispatches it over WhatsApp.
     * Runs in the caller's transaction so a WhatsApp failure rolls back the whole flow.
     */
    @Transactional
    public void generateAndSend(String mobileNumber, OtpPurpose purpose) {
        enforceResendCooldown(mobileNumber, purpose);
        otpRepository.invalidateActive(mobileNumber, purpose);

        String code = generateCode();
        OtpVerification otp = OtpVerification.builder()
                .mobileNumber(mobileNumber)
                .otpCode(passwordEncoder.encode(code))
                .purpose(purpose)
                .attempts((short) 0)
                .used(false)
                .expiresAt(OffsetDateTime.now().plusSeconds(otpProperties.ttlSeconds()))
                .build();
        otpRepository.save(otp);

        whatsAppClient.sendOtp(mobileNumber, code, purpose);
    }

    /**
     * Verifies a submitted code. Runs in its OWN transaction (REQUIRES_NEW) so the
     * attempt counter / used flag persist even when the calling flow later rolls back.
     * Returns a result instead of throwing so the caller controls the error mapping.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public OtpVerifyResult verify(String mobileNumber, OtpPurpose purpose, String code) {
        OtpVerification otp = otpRepository
                .findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(mobileNumber, purpose)
                .orElse(null);

        if (otp == null) {
            return new OtpVerifyResult(OtpVerifyStatus.NOT_FOUND, 0);
        }
        if (otp.isExpired()) {
            otp.setUsed(true);
            otpRepository.save(otp);
            return new OtpVerifyResult(OtpVerifyStatus.EXPIRED, 0);
        }
        if (otp.getAttempts() >= otpProperties.maxAttempts()) {
            otp.setUsed(true);
            otpRepository.save(otp);
            return new OtpVerifyResult(OtpVerifyStatus.MAX_ATTEMPTS, 0);
        }

        if (!passwordEncoder.matches(code, otp.getOtpCode())) {
            short attempts = (short) (otp.getAttempts() + 1);
            otp.setAttempts(attempts);
            int remaining = otpProperties.maxAttempts() - attempts;
            if (remaining <= 0) {
                otp.setUsed(true);
                otpRepository.save(otp);
                return new OtpVerifyResult(OtpVerifyStatus.MAX_ATTEMPTS, 0);
            }
            otpRepository.save(otp);
            return new OtpVerifyResult(OtpVerifyStatus.INVALID, remaining);
        }

        otp.setUsed(true);
        otpRepository.save(otp);
        return new OtpVerifyResult(OtpVerifyStatus.SUCCESS, 0);
    }

    /**
     * Maps a non-success verify result to the matching API error. Static on purpose:
     * callers invoke {@link #verify} cross-bean (so the REQUIRES_NEW proxy applies and the
     * attempt counter is committed) and then map the returned result with this helper.
     */
    public static void ensureSuccess(OtpVerifyResult result) {
        switch (result.status()) {
            case SUCCESS -> { /* ok */ }
            case NOT_FOUND -> throw new ApiException(ErrorCode.OTP_NOT_FOUND);
            case EXPIRED -> throw new ApiException(ErrorCode.OTP_EXPIRED);
            case MAX_ATTEMPTS -> throw new ApiException(ErrorCode.OTP_MAX_ATTEMPTS);
            case INVALID -> throw new ApiException(ErrorCode.OTP_INVALID,
                    "Invalid OTP. " + result.attemptsRemaining() + " attempt(s) remaining");
        }
    }

    public long ttlSeconds() {
        return otpProperties.ttlSeconds();
    }

    public long resendCooldownSeconds() {
        return otpProperties.resendCooldownSeconds();
    }

    private void enforceResendCooldown(String mobileNumber, OtpPurpose purpose) {
        otpRepository.findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(mobileNumber, purpose)
                .ifPresent(latest -> {
                    long elapsed = Duration.between(latest.getCreatedAt(), OffsetDateTime.now()).getSeconds();
                    long remaining = otpProperties.resendCooldownSeconds() - elapsed;
                    if (remaining > 0) {
                        throw new ApiException(ErrorCode.OTP_RESEND_TOO_SOON,
                                "Please wait " + remaining + " second(s) before requesting another OTP");
                    }
                });
    }

    private String generateCode() {
        int digits = otpProperties.length();
        int min = (int) Math.pow(10, digits - 1);
        int bound = (int) Math.pow(10, digits);
        return String.valueOf(min + random.nextInt(bound - min));
    }

    public enum OtpVerifyStatus {
        SUCCESS, NOT_FOUND, EXPIRED, INVALID, MAX_ATTEMPTS
    }

    public record OtpVerifyResult(OtpVerifyStatus status, int attemptsRemaining) {
        public boolean isSuccess() {
            return status == OtpVerifyStatus.SUCCESS;
        }
    }
}
