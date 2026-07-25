package in.maturfpark.service;

import in.maturfpark.domain.entity.MediaAsset;
import in.maturfpark.domain.repository.EventRepository;
import in.maturfpark.domain.repository.GalleryImageRepository;
import in.maturfpark.domain.repository.MediaAssetRepository;
import in.maturfpark.dto.response.MediaResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;

/**
 * Stores and serves uploaded images as binary (bytea) rows. Accepts only web
 * image types and enforces a hard size cap independent of the servlet limit.
 */
@Service
@RequiredArgsConstructor
public class MediaService {

	private static final long MAX_BYTES = 5L * 1024 * 1024; // 5 MB
	private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

	private final MediaAssetRepository mediaAssetRepository;
	private final EventRepository eventRepository;
	private final GalleryImageRepository galleryImageRepository;

	@Transactional
	public MediaResponse store(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new ApiException(ErrorCode.MEDIA_EMPTY);
		}
		String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
		if (!ALLOWED_TYPES.contains(contentType)) {
			throw new ApiException(ErrorCode.MEDIA_UNSUPPORTED_TYPE);
		}
		if (file.getSize() > MAX_BYTES) {
			throw new ApiException(ErrorCode.MEDIA_TOO_LARGE, "Image must be 5 MB or smaller.");
		}

		byte[] bytes;
		try {
			bytes = file.getBytes();
		} catch (IOException ex) {
			throw new ApiException(ErrorCode.INTERNAL_ERROR, "Could not read the uploaded file.");
		}

		MediaAsset asset = MediaAsset.builder().contentType(contentType).fileName(sanitize(file.getOriginalFilename()))
				.byteSize((long) bytes.length).data(bytes).createdBy(SecurityUtil.currentAdminId()).build();
		asset = mediaAssetRepository.save(asset);
		return toResponse(asset);
	}

	@Transactional(readOnly = true)
	public MediaAsset getAsset(Long id) {
		return mediaAssetRepository.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.MEDIA_NOT_FOUND, "Image not found: " + id));
	}

	/** Validates that a media id exists (used when linking media to events/gallery). */
	@Transactional(readOnly = true)
	public void requireExists(Long id) {
		if (id != null && !mediaAssetRepository.existsById(id)) {
			throw new ApiException(ErrorCode.MEDIA_NOT_FOUND, "Image not found: " + id);
		}
	}

	/**
	 * Deletes an uploaded image. Blocked (409) when the image is still referenced
	 * by an event poster/banner or a gallery entry, so no dangling references or
	 * FK violations occur.
	 */
	@Transactional
	public void delete(Long id) {
		if (!mediaAssetRepository.existsById(id)) {
			throw new ApiException(ErrorCode.MEDIA_NOT_FOUND, "Image not found: " + id);
		}
		if (eventRepository.countByPosterMediaIdOrBannerMediaId(id, id) > 0
				|| galleryImageRepository.countByMediaId(id) > 0) {
			throw new ApiException(ErrorCode.MEDIA_IN_USE,
					"This image is used by an event or the gallery. Remove it there first.");
		}
		mediaAssetRepository.deleteById(id);
	}

	private MediaResponse toResponse(MediaAsset asset) {
		return MediaResponse.builder().id(asset.getId()).url("/api/v1/media/" + asset.getId())
				.contentType(asset.getContentType()).fileName(asset.getFileName()).byteSize(asset.getByteSize())
				.build();
	}

	private String sanitize(String name) {
		if (name == null)
			return null;
		String trimmed = name.trim();
		return trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed;
	}
}
