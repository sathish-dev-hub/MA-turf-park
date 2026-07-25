package in.maturfpark.controller;

import in.maturfpark.dto.response.GoogleReviewsResponse;
import in.maturfpark.service.GooglePlacesService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public, read-only feed of live Google reviews (cached 15 minutes). */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class GooglePlacesController {

	private final GooglePlacesService googlePlacesService;

	@GetMapping("/google-reviews")
	public GoogleReviewsResponse googleReviews() {
		return googlePlacesService.getReviews();
	}
}
