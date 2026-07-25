package in.maturfpark.dto.response;

import in.maturfpark.domain.enums.GalleryImageSource;
import lombok.Builder;

@Builder
public record GalleryImageResponse(Long id, Long mediaId, String url, String caption, int sortOrder,
		GalleryImageSource source, boolean active) {
}
