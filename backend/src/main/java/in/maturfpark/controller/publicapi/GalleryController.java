package in.maturfpark.controller.publicapi;

import in.maturfpark.dto.response.GalleryImageResponse;
import in.maturfpark.service.GalleryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/gallery")
@RequiredArgsConstructor
public class GalleryController {

	private final GalleryService galleryService;

	@GetMapping
	public List<GalleryImageResponse> list() {
		return galleryService.listPublic();
	}
}
