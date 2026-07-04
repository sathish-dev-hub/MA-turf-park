package in.maturfpark.controller.admin;

import in.maturfpark.dto.response.NotificationLogResponse;
import in.maturfpark.dto.response.PagedResponse;
import in.maturfpark.service.NotificationQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/notifications")
@RequiredArgsConstructor
public class AdminNotificationController {

    private final NotificationQueryService notificationQueryService;

    @GetMapping
    public PagedResponse<NotificationLogResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PagedResponse.from(notificationQueryService.list(PageRequest.of(page, size)));
    }
}
