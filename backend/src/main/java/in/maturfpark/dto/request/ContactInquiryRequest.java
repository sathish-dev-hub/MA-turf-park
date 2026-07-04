package in.maturfpark.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContactInquiryRequest(

        @NotBlank(message = "name is required")
        @Size(min = 3, max = 120, message = "name must be at least 3 characters")
        String name,

        @Pattern(regexp = "^$|^[6-9]\\d{9}$", message = "mobile must be a valid 10-digit Indian number")
        String mobile,

        @Email(message = "email must be valid")
        @Size(max = 120)
        String email,

        @NotBlank(message = "message is required")
        @Size(max = 2000, message = "message must be at most 2000 characters")
        String message
) {
}
