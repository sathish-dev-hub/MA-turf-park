package in.maturfpark.dto.mapper;

import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.entity.TurfImage;
import in.maturfpark.dto.response.TurfResponse;

import java.math.BigDecimal;
import java.util.List;

public final class TurfMapper {

    private TurfMapper() {
    }

    public static TurfResponse toResponse(Turf turf, List<TurfImage> images,
                                          BigDecimal weekdayRate, BigDecimal weekendRate) {
        List<String> gallery = images.stream().map(TurfImage::getImageUrl).toList();
        String hero = turf.getHeroImageUrl();
        if (hero == null) {
            hero = images.stream()
                    .filter(TurfImage::getHero)
                    .map(TurfImage::getImageUrl)
                    .findFirst()
                    .orElse(gallery.isEmpty() ? null : gallery.get(0));
        }
        return TurfResponse.builder()
                .id(turf.getSlug())
                .slug(turf.getSlug())
                .name(turf.getName())
                .sport(turf.getSport())
                .tagline(turf.getTagline())
                .description(turf.getDescription())
                .highlights(turf.getHighlights())
                .priceWeekday(weekdayRate)
                .priceWeekend(weekendRate)
                .capacity(turf.getCapacity())
                .size(turf.getSize())
                .surface(turf.getSurface())
                .rating(turf.getRating())
                .reviews(turf.getReviewCount())
                .hero(hero)
                .gallery(gallery)
                .accent(turf.getAccentClass())
                .active(turf.getActive())
                .build();
    }
}
