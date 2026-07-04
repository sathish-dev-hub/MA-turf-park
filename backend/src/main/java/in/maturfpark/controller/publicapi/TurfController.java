package in.maturfpark.controller.publicapi;

import in.maturfpark.dto.response.AvailabilityResponse;
import in.maturfpark.dto.response.TurfResponse;
import in.maturfpark.service.AvailabilityService;
import in.maturfpark.service.TurfService;
import in.maturfpark.util.DateTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/turfs")
@RequiredArgsConstructor
public class TurfController {

    private final TurfService turfService;
    private final AvailabilityService availabilityService;

    @GetMapping
    public List<TurfResponse> listTurfs() {
        return turfService.listActive();
    }

    @GetMapping("/{slug}")
    public TurfResponse getTurf(@PathVariable String slug) {
        return turfService.getBySlug(slug);
    }

    @GetMapping("/{slug}/availability")
    public AvailabilityResponse getAvailability(
            @PathVariable String slug,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate target = (date != null) ? date : DateTimeUtil.today();
        return availabilityService.getAvailability(slug, target);
    }
}
