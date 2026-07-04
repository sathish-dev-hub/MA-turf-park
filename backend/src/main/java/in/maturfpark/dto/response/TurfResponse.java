package in.maturfpark.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

@Builder
public record TurfResponse(
        String id,
        String slug,
        String name,
        String sport,
        String tagline,
        String description,
        List<String> highlights,
        BigDecimal priceWeekday,
        BigDecimal priceWeekend,
        String capacity,
        String size,
        String surface,
        BigDecimal rating,
        Integer reviews,
        String hero,
        List<String> gallery,
        String accent,
        Boolean active
) {
}
