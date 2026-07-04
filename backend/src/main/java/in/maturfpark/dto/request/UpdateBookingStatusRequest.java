package in.maturfpark.dto.request;

import in.maturfpark.domain.enums.BookingStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateBookingStatusRequest(

        @NotNull(message = "status is required")
        BookingStatus status,

        @Size(max = 200, message = "reason must be at most 200 characters")
        String reason
) {
}
