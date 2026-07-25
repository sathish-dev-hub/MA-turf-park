package in.maturfpark.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Adds an already-uploaded media asset to the gallery. */
public record GalleryImageRequest(

		@NotNull(message = "mediaId is required") Long mediaId,

		@Size(max = 200) String caption,

		Integer sortOrder) {
}
