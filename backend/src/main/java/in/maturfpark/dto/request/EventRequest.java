package in.maturfpark.dto.request;

import in.maturfpark.domain.enums.EventDisplayLocation;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.Set;

/** Create/update payload for a tournament or event. */
public record EventRequest(

		@NotBlank(message = "title is required") @Size(max = 160) String title,

		@Size(max = 5000) String description,

		Long posterMediaId,

		Long bannerMediaId,

		@NotNull(message = "eventDate is required") LocalDate eventDate,

		@NotNull(message = "displayFrom is required") LocalDate displayFrom,

		@NotNull(message = "displayUntil is required") LocalDate displayUntil,

		@Size(max = 500) String registrationLink,

		Set<EventDisplayLocation> displayLocations,

		@Size(max = 64) String blockTurfSlug,

		@Min(0) @Max(15) Integer blockStartSlot,

		@Min(1) @Max(16) Integer blockEndSlot) {
}
