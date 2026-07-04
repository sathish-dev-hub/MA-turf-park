package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.domain.repository.ArenaSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ArenaSettingsService {

    private static final short SINGLETON_ID = 1;

    private final ArenaSettingsRepository arenaSettingsRepository;

    @Transactional(readOnly = true)
    public ArenaSettings get() {
        return arenaSettingsRepository.findById(SINGLETON_ID)
                .orElseGet(this::defaults);
    }

    private ArenaSettings defaults() {
        return ArenaSettings.builder()
                .id(SINGLETON_ID)
                .arenaName("MA Turf Park")
                .whatsappNumber("918524940394")
                .openSlotIndex((short) 0)
                .closeSlotIndex((short) 15)
                .maxBookingHours((short) 4)
                .bookingWindowDays((short) 7)
                .timezone("Asia/Kolkata")
                .currency("INR")
                .build();
    }
}
