package in.maturfpark.dto.response;

import in.maturfpark.domain.enums.EventDisplayLocation;
import in.maturfpark.domain.enums.EventStatus;
import lombok.Builder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Set;

@Builder
public record EventResponse(Long id, String title, String description, Long posterMediaId, String posterUrl,
		Long bannerMediaId, String bannerUrl, LocalDate eventDate, LocalDate displayFrom, LocalDate displayUntil,
		String registrationLink, EventStatus status, Set<EventDisplayLocation> displayLocations, String blockTurfSlug,
		Short blockStartSlot, Short blockEndSlot, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
}
