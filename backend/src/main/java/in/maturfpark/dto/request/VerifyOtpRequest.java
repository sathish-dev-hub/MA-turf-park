package in.maturfpark.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(

        @NotBlank(message = "mobile is required")
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "mobile must be a valid 10-digit Indian number")
        String mobile,

        @NotBlank(message = "otp is required")
        @Pattern(regexp = "^\\d{6}$", message = "otp must be 6 digits")
        String otp
) {
}
