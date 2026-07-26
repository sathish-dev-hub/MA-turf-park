package in.maturfpark.controller.admin;

import in.maturfpark.dto.response.AdminUserResponse;
import in.maturfpark.dto.response.PagedResponse;
import in.maturfpark.service.AdminUserService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@Validated
public class AdminUserController {

	private final AdminUserService adminUserService;

	@GetMapping
	public PagedResponse<AdminUserResponse> list(@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) {
		return PagedResponse.from(adminUserService.list(PageRequest.of(page, size)));
	}

	@PatchMapping("/{id}/active")
	public AdminUserResponse setActive(@PathVariable Long id, @RequestParam boolean active) {
		return adminUserService.setActive(id, active);
	}
}
