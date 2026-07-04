package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.dto.response.ArenaConfigResponse;
import in.maturfpark.dto.response.TimeSlotResponse;
import in.maturfpark.util.SlotTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ConfigService {

    private final ArenaSettingsService arenaSettingsService;

    @Transactional(readOnly = true)
    public ArenaConfigResponse getConfig() {
        ArenaSettings settings = arenaSettingsService.get();
        return ArenaConfigResponse.builder()
                .arenaName(settings.getArenaName())
                .whatsappNumber(settings.getWhatsappNumber())
                .contactPhonePrimary(settings.getContactPhonePrimary())
                .contactPhoneSecondary(settings.getContactPhoneSecondary())
                .contactEmail(settings.getContactEmail())
                .addressLine(settings.getAddressLine())
                .maxBookingHours(settings.getMaxBookingHours())
                .bookingWindowDays(settings.getBookingWindowDays())
                .timezone(settings.getTimezone())
                .currency(settings.getCurrency())
                .slots(buildSlots())
                .build();
    }

    private List<TimeSlotResponse> buildSlots() {
        List<TimeSlotResponse> slots = new ArrayList<>();
        for (int i = SlotTimeUtil.FIRST_INDEX; i <= SlotTimeUtil.LAST_INDEX; i++) {
            slots.add(new TimeSlotResponse(
                    i,
                    SlotTimeUtil.startLabel(i),
                    SlotTimeUtil.endLabel(i),
                    SlotTimeUtil.startLabel(i) + " – " + SlotTimeUtil.endLabel(i)));
        }
        return slots;
    }
}
