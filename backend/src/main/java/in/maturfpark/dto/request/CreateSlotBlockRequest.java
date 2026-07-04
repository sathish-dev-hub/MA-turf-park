package in.maturfpark.dto.request;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record CreateSlotBlockRequest(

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

        @NotBlank(message = "reason is required")
        @Size(max = 200, message = "reason must be at most 200 characters")
        String reason,

        @Size(max = 2000, message = "notes must be at most 2000 characters")
        String notes
) {
}
