package in.maturfpark.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Builder
public record BookingResponse(
        String id,
        String name,
        String mobile,
        String turfId,
        LocalDate date,
        String time,
        int hours,
        String status,
        String paymentStatus,
        BigDecimal hourlyRate,
        BigDecimal totalAmount,
        String notes,
        OffsetDateTime createdAt,
        String whatsappUrl
) {
}
