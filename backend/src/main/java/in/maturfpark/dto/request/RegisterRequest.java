package in.maturfpark.dto.request;

import jakarta.validation.constraints.*;

/**
 * Customer self-registration. Identity is the mobile number (verified over
 * WhatsApp OTP); email and password confirmation are intentionally not collected.
 */
public record RegisterRequest(

        @NotBlank(message = "fullName is required")
        @Size(min = 3, max = 120, message = "fullName must be 3-120 characters")
        String fullName,

        @NotBlank(message = "mobile is required")
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "mobile must be a valid 10-digit Indian number")
        String mobile,

        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must be 8-72 characters")
        String password
) {
}
