package in.maturfpark.dto.response;

import lombok.Builder;

import java.util.List;

/**
 * Aggregated Google reviews payload. {@code available=false} signals the UI to
 * show its fallback ("Unable to load reviews") while still offering the
 * Google links.
 */
@Builder
public record GoogleReviewsResponse(boolean available, double rating, int totalReviews, List<GoogleReviewDTO> reviews,
		String googleReviewsUrl, String writeReviewUrl) {
}
