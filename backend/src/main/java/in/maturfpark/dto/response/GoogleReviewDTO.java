package in.maturfpark.dto.response;

import lombok.Builder;

/** A single Google review, normalised from the Places API response. */
@Builder
public record GoogleReviewDTO(String authorName, String profilePhotoUrl, int rating, String relativeTime, String text,
		long time, String authorUrl) {
}
