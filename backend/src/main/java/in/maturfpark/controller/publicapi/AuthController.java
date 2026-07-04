package in.maturfpark.controller.publicapi;

import in.maturfpark.dto.request.*;
import in.maturfpark.dto.response.AuthResponse;
import in.maturfpark.dto.response.MessageResponse;
import in.maturfpark.dto.response.OtpChallengeResponse;
import in.maturfpark.service.UserAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Public customer authentication endpoints: registration + WhatsApp OTP mobile
 * verification, login, and OTP-based password reset. All routes are permitted in
 * {@code SecurityConfig} under {@code /api/v1/auth/**}.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserAuthService userAuthService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public OtpChallengeResponse register(@Valid @RequestBody RegisterRequest request) {
        return userAuthService.register(request);
    }

    @PostMapping("/verify-otp")
    public AuthResponse verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return userAuthService.verifyRegistrationOtp(request);
    }

    @PostMapping("/resend-otp")
    public OtpChallengeResponse resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        return userAuthService.resendOtp(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody UserLoginRequest request) {
        return userAuthService.login(request);
    }

    @PostMapping("/forgot-password")
    public OtpChallengeResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return userAuthService.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return userAuthService.resetPassword(request);
    }
}
