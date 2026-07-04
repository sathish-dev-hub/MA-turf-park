package in.maturfpark.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Builder
public record AvailabilityResponse(
        String turfId,
        LocalDate date,
        List<String> bookedSlots,
        Map<Integer, List<String>> availableStarts,
        BigDecimal pricePerHour,
        boolean weekend
) {
}
