package in.maturfpark.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Step 1 of a mobile change: request a WhatsApp OTP to the new number. */
public record ChangeMobileRequest(

		@NotBlank(message = "New mobile number is required") @Pattern(regexp = "\\d{10}", message = "Mobile must be exactly 10 digits") String newMobile) {
}
