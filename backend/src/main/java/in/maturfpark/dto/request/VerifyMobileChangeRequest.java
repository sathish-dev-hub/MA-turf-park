package in.maturfpark.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Step 2 of a mobile change: verify the OTP and apply the new number. */
public record VerifyMobileChangeRequest(

		@NotBlank(message = "New mobile number is required") @Pattern(regexp = "\\d{10}", message = "Mobile must be exactly 10 digits") String newMobile,

		@NotBlank(message = "OTP is required") String otp) {
}
