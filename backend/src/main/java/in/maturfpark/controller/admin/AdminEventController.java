package in.maturfpark.controller.admin;

import in.maturfpark.dto.request.EventRequest;
import in.maturfpark.dto.response.EventResponse;
import in.maturfpark.service.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/events")
@RequiredArgsConstructor
public class AdminEventController {

	private final EventService eventService;

	@GetMapping
	public List<EventResponse> list() {
		return eventService.listAll();
	}

	@GetMapping("/{id}")
	public EventResponse get(@PathVariable Long id) {
		return eventService.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public EventResponse create(@Valid @RequestBody EventRequest request) {
		return eventService.create(request);
	}

	@PutMapping("/{id}")
	public EventResponse update(@PathVariable Long id, @Valid @RequestBody EventRequest request) {
		return eventService.update(id, request);
	}

	@PostMapping("/{id}/publish")
	public EventResponse publish(@PathVariable Long id) {
		return eventService.publish(id);
	}

	@PostMapping("/{id}/unpublish")
	public EventResponse unpublish(@PathVariable Long id) {
		return eventService.unpublish(id);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long id) {
		eventService.delete(id);
	}
}
