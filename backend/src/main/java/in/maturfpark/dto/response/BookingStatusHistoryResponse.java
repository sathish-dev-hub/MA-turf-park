package in.maturfpark.dto.response;

import lombok.Builder;

import java.time.OffsetDateTime;

@Builder
public record BookingStatusHistoryResponse(
        String fromStatus,
        String toStatus,
        Long changedBy,
        OffsetDateTime changedAt,
        String reason
) {
}
