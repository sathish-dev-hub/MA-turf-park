package in.maturfpark.service;

import in.maturfpark.domain.entity.User;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.domain.repository.UserRepository;
import in.maturfpark.dto.mapper.UserMapper;
import in.maturfpark.dto.request.*;
import in.maturfpark.dto.response.AuthResponse;
import in.maturfpark.dto.response.MessageResponse;
import in.maturfpark.dto.response.OtpChallengeResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

/**
 * Customer authentication: registration with WhatsApp OTP mobile verification,
 * login, and OTP-based password reset. Follows the layered pattern — all business
 * rules live here; persistence via repositories, OTP handling via {@link OtpService}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final UserRepository userRepository;
    private final OtpService otpService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    /** Step 1 of registration: create the (unverified) account and send an OTP. */
    @Transactional
    public OtpChallengeResponse register(RegisterRequest request) {
        String mobile = request.mobile().trim();

        User user = userRepository.findByMobileNumber(mobile).orElse(null);
        // Only a fully-verified account blocks re-registration. An account that was
        // created but never OTP-verified is treated as an in-progress signup: we
        // refresh its details and re-send the OTP so the user isn't stuck.
        if (user != null && Boolean.TRUE.equals(user.getMobileVerified())) {
            throw new ApiException(ErrorCode.MOBILE_ALREADY_EXISTS);
        }

        if (user == null) {
            user = User.builder()
                    .mobileNumber(mobile)
                    .mobileVerified(false)
                    .active(true)
                    .build();
        }
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        userRepository.save(user);

        otpService.generateAndSend(mobile, OtpPurpose.REGISTRATION);
        log.info("Registration OTP issued for {} (pending mobile verification)", mobile);

        return otpChallenge(OtpPurpose.REGISTRATION,
                "OTP sent to your WhatsApp number. Verify to activate your account.");
    }

    /** Step 2 of registration: verify the OTP, mark the mobile verified, auto-login. */
    @Transactional
    public AuthResponse verifyRegistrationOtp(VerifyOtpRequest request) {
        String mobile = request.mobile().trim();
        User user = userRepository.findByMobileNumber(mobile)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));

        if (Boolean.TRUE.equals(user.getMobileVerified())) {
            throw new ApiException(ErrorCode.MOBILE_ALREADY_VERIFIED);
        }

        OtpService.ensureSuccess(otpService.verify(mobile, OtpPurpose.REGISTRATION, request.otp()));

        user.setMobileVerified(true);
        user.setLastLoginAt(OffsetDateTime.now());
        return buildAuthResponse(user);
    }

    /** Re-send an OTP for registration or password reset (respects the resend cool-down). */
    @Transactional
    public OtpChallengeResponse resendOtp(ResendOtpRequest request) {
        String mobile = request.mobile().trim();
        OtpPurpose purpose = request.purpose();

        User user = userRepository.findByMobileNumber(mobile).orElse(null);
        if (purpose == OtpPurpose.REGISTRATION) {
            if (user == null) {
                throw new ApiException(ErrorCode.USER_NOT_FOUND);
            }
            if (Boolean.TRUE.equals(user.getMobileVerified())) {
                throw new ApiException(ErrorCode.MOBILE_ALREADY_VERIFIED);
            }
            otpService.generateAndSend(mobile, purpose);
        } else if (user != null && Boolean.TRUE.equals(user.getActive())) {
            // PASSWORD_RESET: send silently only if the account exists (avoid enumeration).
            otpService.generateAndSend(mobile, purpose);
        }

        return otpChallenge(purpose, "OTP resent to your WhatsApp number.");
    }

    /** Password login for a verified customer. */
    @Transactional
    public AuthResponse login(UserLoginRequest request) {
        String mobile = request.mobile().trim();
        User user = userRepository.findByMobileNumber(mobile)
                .filter(u -> Boolean.TRUE.equals(u.getActive()))
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Invalid mobile or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid mobile or password");
        }
        if (!Boolean.TRUE.equals(user.getMobileVerified())) {
            throw new ApiException(ErrorCode.MOBILE_NOT_VERIFIED,
                    "Please verify your mobile number before logging in");
        }

        user.setLastLoginAt(OffsetDateTime.now());
        return buildAuthResponse(user);
    }

    /** Forgot-password step 1: send a reset OTP. Always returns success to prevent user enumeration. */
    @Transactional
    public OtpChallengeResponse forgotPassword(ForgotPasswordRequest request) {
        String mobile = request.mobile().trim();
        userRepository.findByMobileNumber(mobile)
                .filter(u -> Boolean.TRUE.equals(u.getActive()))
                .ifPresent(u -> otpService.generateAndSend(mobile, OtpPurpose.PASSWORD_RESET));

        return otpChallenge(OtpPurpose.PASSWORD_RESET,
                "If the number is registered, an OTP has been sent to your WhatsApp.");
    }

    /** Forgot-password step 2: verify the reset OTP and set the new password. */
    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        String mobile = request.mobile().trim();

        OtpService.ensureSuccess(otpService.verify(mobile, OtpPurpose.PASSWORD_RESET, request.otp()));

        User user = userRepository.findByMobileNumber(mobile)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        log.info("Password reset for user {}", mobile);

        return MessageResponse.builder()
                .message("Password reset successful. You can now log in.")
                .build();
    }

    private AuthResponse buildAuthResponse(User user) {
        String token = tokenProvider.generateUserToken(user.getId(), user.getMobileNumber(), user.getFullName());
        return AuthResponse.builder()
                .accessToken(token)
                .expiresIn(tokenProvider.expirationSeconds())
                .user(UserMapper.toSummary(user))
                .build();
    }

    private OtpChallengeResponse otpChallenge(OtpPurpose purpose, String message) {
        return OtpChallengeResponse.builder()
                .message(message)
                .purpose(purpose)
                .expiresInSeconds(otpService.ttlSeconds())
                .resendAvailableInSeconds(otpService.resendCooldownSeconds())
                .build();
    }
}
