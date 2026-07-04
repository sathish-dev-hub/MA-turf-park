package in.maturfpark.dto.request;

import jakarta.validation.constraints.*;

/** Forgot-password step 2: verify the WhatsApp OTP and set a new password. */
public record ResetPasswordRequest(

        @NotBlank(message = "mobile is required")
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "mobile must be a valid 10-digit Indian number")
        String mobile,

        @NotBlank(message = "otp is required")
        @Pattern(regexp = "^\\d{6}$", message = "otp must be 6 digits")
        String otp,

        @NotBlank(message = "newPassword is required")
        @Size(min = 8, max = 72, message = "newPassword must be 8-72 characters")
        String newPassword
) {
}
