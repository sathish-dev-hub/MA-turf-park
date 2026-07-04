package in.maturfpark.dto.request;

import in.maturfpark.domain.enums.OtpPurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ResendOtpRequest(

        @NotBlank(message = "mobile is required")
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "mobile must be a valid 10-digit Indian number")
        String mobile,

        @NotNull(message = "purpose is required (REGISTRATION or PASSWORD_RESET)")
        OtpPurpose purpose
) {
}
