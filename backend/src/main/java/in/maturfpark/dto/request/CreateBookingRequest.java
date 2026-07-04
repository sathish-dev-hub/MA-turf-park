package in.maturfpark.dto.request;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record CreateBookingRequest(

        @NotBlank(message = "turfId is required")
        String turfId,

        @NotNull(message = "date is required")
        @FutureOrPresent(message = "date cannot be in the past")
        LocalDate date,

        @NotNull(message = "startSlotIndex is required")
        @Min(value = 0, message = "startSlotIndex must be between 0 and 15")
        @Max(value = 15, message = "startSlotIndex must be between 0 and 15")
        Integer startSlotIndex,

        @NotNull(message = "hours is required")
        @Min(value = 1, message = "hours must be between 1 and 4")
        @Max(value = 4, message = "hours must be between 1 and 4")
        Integer hours,

        @NotBlank(message = "name is required")
        @Size(min = 3, max = 120, message = "name must be at least 3 characters")
        String name,

        @NotBlank(message = "mobile is required")
        @Pattern(regexp = "^[6-9]\\d{9}$", message = "mobile must be a valid 10-digit Indian number")
        String mobile
) {
}
