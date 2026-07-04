package in.maturfpark.dto.response;

import lombok.Builder;

import java.time.OffsetDateTime;

@Builder
public record NotificationLogResponse(
        Long id,
        Long bookingId,
        String channel,
        String recipient,
        String messageBody,
        String deliveryType,
        String status,
        OffsetDateTime createdAt
) {
}
