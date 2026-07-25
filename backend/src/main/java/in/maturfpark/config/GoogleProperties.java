package in.maturfpark.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Google Places settings (bound from {@code app.google.*}). Only the API key
 * and Place ID are stored; both come from environment variables. When unset,
 * the reviews endpoint returns an "unavailable" payload so the UI can fall back.
 */
@ConfigurationProperties(prefix = "app.google")
public record GoogleProperties(String apiKey, String placeId) {

	public boolean configured() {
		return apiKey != null && !apiKey.isBlank() && placeId != null && !placeId.isBlank();
	}

	/** Deep link that opens the Google "write a review" dialog for this place. */
	public String writeReviewUrl() {
		return (placeId == null || placeId.isBlank()) ? null
				: "https://search.google.com/local/writereview?placeid=" + placeId;
	}

	/** Public Google reviews listing for this place. */
	public String reviewsUrl() {
		return (placeId == null || placeId.isBlank()) ? null
				: "https://search.google.com/local/reviews?placeid=" + placeId;
	}
}
