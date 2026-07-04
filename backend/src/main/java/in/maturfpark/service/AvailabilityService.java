package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.domain.entity.SlotReservation;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.ReservationStatus;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.dto.response.AvailabilityResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.util.SlotTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final SlotReservationRepository slotReservationRepository;
    private final TurfService turfService;
    private final PricingService pricingService;
    private final ArenaSettingsService arenaSettingsService;

    /** Slot indices already occupied (active reservations) for a turf on a date. */
    @Transactional(readOnly = true)
    public Set<Integer> bookedIndices(Long turfId, LocalDate date) {
        return slotReservationRepository
                .findByTurfIdAndSlotDateAndStatus(turfId, date, ReservationStatus.ACTIVE)
                .stream()
                .map(SlotReservation::getSlotIndex)
                .map(Short::intValue)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Transactional(readOnly = true)
    public AvailabilityResponse getAvailability(String slug, LocalDate date) {
        Turf turf = turfService.requireActiveTurf(slug);
        ArenaSettings settings = arenaSettingsService.get();
        Set<Integer> booked = bookedIndices(turf.getId(), date);

        List<String> bookedLabels = booked.stream().map(SlotTimeUtil::startLabel).toList();

        Map<Integer, List<String>> availableStarts = new LinkedHashMap<>();
        int maxHours = settings.getMaxBookingHours();
        for (int hours = 1; hours <= maxHours; hours++) {
            availableStarts.put(hours, computeStarts(booked, hours));
        }

        return AvailabilityResponse.builder()
                .turfId(turf.getSlug())
                .date(date)
                .bookedSlots(bookedLabels)
                .availableStarts(availableStarts)
                .pricePerHour(pricingService.resolveHourlyRate(turf.getId(), date))
                .weekend(in.maturfpark.util.DateTimeUtil.isWeekend(date))
                .build();
    }

    /** Validates that every slot in the requested range is free, else throws SLOT_UNAVAILABLE. */
    @Transactional(readOnly = true)
    public void assertRangeAvailable(Long turfId, LocalDate date, int startIndex, int hours) {
        if (!SlotTimeUtil.fitsWindow(startIndex, hours)) {
            throw new ApiException(ErrorCode.SLOT_OUT_OF_RANGE,
                    "Requested slots exceed arena open hours (06:00 AM - 10:00 PM).");
        }
        Set<Integer> booked = bookedIndices(turfId, date);
        for (int index : SlotTimeUtil.occupiedIndices(startIndex, hours)) {
            if (booked.contains(index)) {
                throw new ApiException(ErrorCode.SLOT_UNAVAILABLE,
                        "Slot " + SlotTimeUtil.startLabel(index) + " is already reserved.");
            }
        }
    }

    private List<String> computeStarts(Set<Integer> booked, int hours) {
        List<String> starts = new ArrayList<>();
        for (int i = SlotTimeUtil.FIRST_INDEX; i + hours - 1 <= SlotTimeUtil.LAST_INDEX; i++) {
            boolean free = true;
            for (int j = 0; j < hours; j++) {
                if (booked.contains(i + j)) {
                    free = false;
                    break;
                }
            }
            if (free) {
                starts.add(SlotTimeUtil.startLabel(i));
            }
        }
        return starts;
    }
}
