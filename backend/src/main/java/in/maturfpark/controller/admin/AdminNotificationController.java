package in.maturfpark.controller.admin;

import in.maturfpark.dto.request.BroadcastRequest;
import in.maturfpark.dto.response.MessageResponse;
import in.maturfpark.dto.response.NotificationLogResponse;
import in.maturfpark.dto.response.PagedResponse;
import in.maturfpark.service.NotificationQueryService;
import in.maturfpark.service.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/notifications")
@RequiredArgsConstructor
@Validated
public class AdminNotificationController {

	private final NotificationQueryService notificationQueryService;
	private final NotificationService notificationService;

	@GetMapping
	public PagedResponse<NotificationLogResponse> list(@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return PagedResponse.from(notificationQueryService.list(PageRequest.of(page, size)));
	}

	@PostMapping("/broadcast")
	public MessageResponse broadcast(@Valid @RequestBody BroadcastRequest request) {
		int sent = notificationService.broadcast(request.message());
		return MessageResponse.builder().message("Broadcast sent to " + sent + " user(s).").build();
	}
}
