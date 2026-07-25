package in.maturfpark.service;

import in.maturfpark.domain.entity.Event;
import in.maturfpark.domain.entity.GalleryImage;
import in.maturfpark.domain.enums.EventDisplayLocation;
import in.maturfpark.domain.enums.EventStatus;
import in.maturfpark.domain.enums.GalleryImageSource;
import in.maturfpark.domain.repository.EventRepository;
import in.maturfpark.domain.repository.GalleryImageRepository;
import in.maturfpark.dto.request.GalleryImageRequest;
import in.maturfpark.dto.response.GalleryImageResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.util.DateTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Gallery images: admin-managed uploads plus the auto-included images of
 * published events tagged for the gallery.
 */
@Service
@RequiredArgsConstructor
public class GalleryService {

	private final GalleryImageRepository galleryImageRepository;
	private final EventRepository eventRepository;
	private final MediaService mediaService;

	@Transactional
	public GalleryImageResponse add(GalleryImageRequest request) {
		mediaService.requireExists(request.mediaId());
		GalleryImage image = GalleryImage.builder().mediaId(request.mediaId()).caption(request.caption())
				.sortOrder(request.sortOrder() == null ? 0 : request.sortOrder()).source(GalleryImageSource.MANUAL)
				.active(true).build();
		image = galleryImageRepository.save(image);
		return toResponse(image);
	}

	@Transactional(readOnly = true)
	public List<GalleryImageResponse> listAll() {
		return galleryImageRepository.findAllByOrderBySortOrderAscIdDesc().stream().map(this::toResponse).toList();
	}

	@Transactional
	public void delete(Long id) {
		GalleryImage image = galleryImageRepository.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.GALLERY_IMAGE_NOT_FOUND, "Gallery image not found: " + id));
		Long mediaId = image.getMediaId();
		galleryImageRepository.delete(image);
		galleryImageRepository.flush();
		// Clean up the underlying upload too, unless it's still used elsewhere.
		try {
			mediaService.delete(mediaId);
		} catch (ApiException ignored) {
			// MEDIA_IN_USE (shared with an event) — keep the file.
		}
	}

	/** Public gallery: active manual images + published event (GALLERY) images. */
	@Transactional(readOnly = true)
	public List<GalleryImageResponse> listPublic() {
		List<GalleryImageResponse> result = new ArrayList<>(
				galleryImageRepository.findByActiveTrueOrderBySortOrderAscIdDesc().stream().map(this::toResponse)
						.toList());

		for (Event event : eventRepository.findActive(EventStatus.PUBLISHED, DateTimeUtil.today())) {
			if (!event.getDisplayLocations().contains(EventDisplayLocation.GALLERY)) {
				continue;
			}
			Long mediaId = event.getPosterMediaId() != null ? event.getPosterMediaId() : event.getBannerMediaId();
			if (mediaId != null) {
				result.add(GalleryImageResponse.builder().id(null).mediaId(mediaId).url("/api/v1/media/" + mediaId)
						.caption(event.getTitle()).sortOrder(0).source(GalleryImageSource.EVENT).active(true).build());
			}
		}
		return result;
	}

	private GalleryImageResponse toResponse(GalleryImage image) {
		return GalleryImageResponse.builder().id(image.getId()).mediaId(image.getMediaId())
				.url("/api/v1/media/" + image.getMediaId()).caption(image.getCaption())
				.sortOrder(image.getSortOrder()).source(image.getSource()).active(image.getActive()).build();
	}
}
