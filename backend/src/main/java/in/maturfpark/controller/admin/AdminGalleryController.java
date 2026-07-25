package in.maturfpark.controller.admin;

import in.maturfpark.dto.request.GalleryImageRequest;
import in.maturfpark.dto.response.GalleryImageResponse;
import in.maturfpark.service.GalleryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/gallery")
@RequiredArgsConstructor
public class AdminGalleryController {

	private final GalleryService galleryService;

	@GetMapping
	public List<GalleryImageResponse> list() {
		return galleryService.listAll();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public GalleryImageResponse add(@Valid @RequestBody GalleryImageRequest request) {
		return galleryService.add(request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long id) {
		galleryService.delete(id);
	}
}
