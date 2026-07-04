package in.maturfpark.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Builder
public record AdminBookingResponse(
        Long id,
        String bookingCode,
        String turfId,
        String turfName,
        String customerName,
        String customerMobile,
        LocalDate date,
        String time,
        int hours,
        String status,
        String paymentStatus,
        BigDecimal hourlyRate,
        BigDecimal totalAmount,
        String source,
        String notes,
        OffsetDateTime createdAt,
        List<BookingStatusHistoryResponse> history
) {
}
