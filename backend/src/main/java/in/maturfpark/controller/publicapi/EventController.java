package in.maturfpark.controller.publicapi;

import in.maturfpark.dto.response.EventResponse;
import in.maturfpark.service.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Public feed of currently-active (published + in-window) events. */
@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {

	private final EventService eventService;

	@GetMapping("/active")
	public List<EventResponse> active() {
		return eventService.listActive();
	}

	/** Public single-event details, exposed only while the event is active. */
	@GetMapping("/{id}")
	public EventResponse get(@PathVariable Long id) {
		return eventService.getActive(id);
	}
}
