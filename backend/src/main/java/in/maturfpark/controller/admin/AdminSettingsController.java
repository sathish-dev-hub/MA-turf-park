package in.maturfpark.controller.admin;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.dto.request.SettingsRequest;
import in.maturfpark.dto.response.SettingsResponse;
import in.maturfpark.service.ArenaSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/settings")
@RequiredArgsConstructor
public class AdminSettingsController {

	private final ArenaSettingsService arenaSettingsService;

	@GetMapping
	public SettingsResponse get() {
		return toResponse(arenaSettingsService.get());
	}

	@PutMapping
	public SettingsResponse update(@Valid @RequestBody SettingsRequest request) {
		return toResponse(arenaSettingsService.update(request));
	}

	private SettingsResponse toResponse(ArenaSettings s) {
		return SettingsResponse.builder().arenaName(s.getArenaName()).whatsappNumber(s.getWhatsappNumber())
				.contactPhonePrimary(s.getContactPhonePrimary()).contactPhoneSecondary(s.getContactPhoneSecondary())
				.contactEmail(s.getContactEmail()).addressLine(s.getAddressLine()).openSlotIndex(s.getOpenSlotIndex())
				.closeSlotIndex(s.getCloseSlotIndex()).maxBookingHours(s.getMaxBookingHours())
				.bookingWindowDays(s.getBookingWindowDays()).timezone(s.getTimezone()).currency(s.getCurrency()).build();
	}
}
