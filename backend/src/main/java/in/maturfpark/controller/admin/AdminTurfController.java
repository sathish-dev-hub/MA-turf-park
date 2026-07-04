package in.maturfpark.controller.admin;

import in.maturfpark.dto.response.TurfResponse;
import in.maturfpark.service.TurfService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/turfs")
@RequiredArgsConstructor
public class AdminTurfController {

	private final TurfService turfService;

	@GetMapping
	public List<TurfResponse> listAll() {
		return turfService.listAll();
	}
}
