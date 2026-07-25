package in.maturfpark.controller;

import in.maturfpark.domain.entity.MediaAsset;
import in.maturfpark.dto.response.MediaResponse;
import in.maturfpark.service.MediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

/**
 * Uploads (admin, secured under /admin/**) and serves (public GET) image assets
 * stored as bytea in Postgres.
 */
@RestController
@RequiredArgsConstructor
public class MediaController {

	private final MediaService mediaService;

	@PostMapping(value = "/api/v1/admin/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public MediaResponse upload(@RequestParam("file") MultipartFile file) {
		return mediaService.store(file);
	}

	@GetMapping("/api/v1/media/{id}")
	public ResponseEntity<byte[]> serve(@PathVariable Long id) {
		MediaAsset asset = mediaService.getAsset(id);
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(asset.getContentType()))
				.cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic()).body(asset.getData());
	}

	@DeleteMapping("/api/v1/admin/media/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long id) {
		mediaService.delete(id);
	}
}
