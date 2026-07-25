package in.maturfpark.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Direct profile edit (no OTP): full name and optional profile photo. */
public record UpdateProfileRequest(

		@NotBlank(message = "Name is required") @Size(min = 3, max = 50, message = "Name must be 3-50 characters") String fullName,

		Long profileImageId) {
}
