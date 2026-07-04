package in.maturfpark.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Builder
public record SlotBlockResponse(
        Long id,
        String turfId,
        LocalDate date,
        int startSlotIndex,
        int hours,
        String timeRange,
        String reason,
        String notes,
        boolean active,
        Long createdBy,
        OffsetDateTime createdAt
) {
}
