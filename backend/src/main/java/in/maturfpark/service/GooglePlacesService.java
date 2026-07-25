package in.maturfpark.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import in.maturfpark.config.GoogleProperties;
import in.maturfpark.dto.response.GoogleReviewDTO;
import in.maturfpark.dto.response.GoogleReviewsResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Fetches Google reviews via the Places Details API and caches the aggregated
 * result for 15 minutes to limit quota usage. Never throws to callers: any
 * failure yields an "unavailable" payload (still carrying the Google links) so
 * the UI can render its fallback.
 */
@Slf4j
@Service
public class GooglePlacesService {

	private static final Duration CACHE_TTL = Duration.ofMinutes(15);
	private static final String DETAILS_URL = "https://maps.googleapis.com/maps/api/place/details/json";

	private final GoogleProperties properties;
	private final RestClient restClient;

	private volatile GoogleReviewsResponse cached;
	private volatile Instant cachedAt;

	public GooglePlacesService(GoogleProperties properties) {
		this.properties = properties;
		ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.DEFAULTS
				.withConnectTimeout(Duration.ofSeconds(5)).withReadTimeout(Duration.ofSeconds(10));
		this.restClient = RestClient.builder().requestFactory(ClientHttpRequestFactories.get(settings)).build();
	}

	public GoogleReviewsResponse getReviews() {
		GoogleReviewsResponse snapshot = cached;
		if (snapshot != null && cachedAt != null && Instant.now().isBefore(cachedAt.plus(CACHE_TTL))) {
			return snapshot;
		}
		return refresh();
	}

	private synchronized GoogleReviewsResponse refresh() {
		// Another thread may have refreshed while we waited on the lock.
		if (cached != null && cachedAt != null && Instant.now().isBefore(cachedAt.plus(CACHE_TTL))) {
			return cached;
		}
		GoogleReviewsResponse result = properties.configured() ? fetchFromGoogle() : unavailable();
		cached = result;
		cachedAt = Instant.now();
		return result;
	}

	private GoogleReviewsResponse fetchFromGoogle() {
		try {
			String url = UriComponentsBuilder.fromHttpUrl(DETAILS_URL).queryParam("place_id", properties.placeId())
					.queryParam("fields", "rating,user_ratings_total,reviews,url").queryParam("reviews_sort", "newest")
					.queryParam("key", properties.apiKey()).toUriString();

			PlaceDetailsEnvelope envelope = restClient.get().uri(url).retrieve().body(PlaceDetailsEnvelope.class);

			if (envelope == null || !"OK".equalsIgnoreCase(envelope.status()) || envelope.result() == null) {
				log.warn("Google Places returned status {}", envelope == null ? "null" : envelope.status());
				return unavailable();
			}

			PlaceResult place = envelope.result();
			List<GoogleReviewDTO> reviews = place.reviews() == null ? List.of()
					: place.reviews().stream().map(this::toDto).toList();

			return GoogleReviewsResponse.builder().available(true)
					.rating(place.rating() == null ? 0d : place.rating())
					.totalReviews(place.user_ratings_total() == null ? 0 : place.user_ratings_total()).reviews(reviews)
					.googleReviewsUrl(place.url() != null ? place.url() : properties.reviewsUrl())
					.writeReviewUrl(properties.writeReviewUrl()).build();
		} catch (Exception exception) {
			log.error("Failed to fetch Google reviews: {}", exception.getMessage());
			return unavailable();
		}
	}

	private GoogleReviewsResponse unavailable() {
		return GoogleReviewsResponse.builder().available(false).rating(0d).totalReviews(0).reviews(List.of())
				.googleReviewsUrl(properties.reviewsUrl()).writeReviewUrl(properties.writeReviewUrl()).build();
	}

	private GoogleReviewDTO toDto(PlaceReview review) {
		return GoogleReviewDTO.builder().authorName(review.author_name()).profilePhotoUrl(review.profile_photo_url())
				.rating(review.rating() == null ? 0 : review.rating())
				.relativeTime(review.relative_time_description()).text(review.text())
				.time(review.time() == null ? 0L : review.time()).authorUrl(review.author_url()).build();
	}

	// ---- Google Places API response shapes (snake_case matches the JSON) ----

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record PlaceDetailsEnvelope(String status, PlaceResult result) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record PlaceResult(Double rating, Integer user_ratings_total, List<PlaceReview> reviews, String url) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record PlaceReview(String author_name, String author_url, String profile_photo_url, Integer rating,
			String relative_time_description, String text, Long time) {
	}
}
