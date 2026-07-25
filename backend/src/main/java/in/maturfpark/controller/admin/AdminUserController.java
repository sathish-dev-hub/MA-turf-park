package in.maturfpark.controller.admin;

import in.maturfpark.dto.response.AdminUserResponse;
import in.maturfpark.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

	private final AdminUserService adminUserService;

	@GetMapping
	public List<AdminUserResponse> list() {
		return adminUserService.listAll();
	}

	@PatchMapping("/{id}/active")
	public AdminUserResponse setActive(@PathVariable Long id, @RequestParam boolean active) {
		return adminUserService.setActive(id, active);
	}
}
