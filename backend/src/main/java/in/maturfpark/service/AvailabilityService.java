package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.domain.entity.SlotBlock;
import in.maturfpark.domain.entity.SlotReservation;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.enums.ReservationStatus;
import in.maturfpark.domain.repository.SlotBlockRepository;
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
import java.util.HashMap;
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
	private final SlotBlockRepository slotBlockRepository;
	private final TurfService turfService;
	private final PricingService pricingService;
	private final ArenaSettingsService arenaSettingsService;

	/** A slot occupied by a manual block or tournament, keyed by index -> reason. */
	private Map<Integer, String> blockedIndicesWithReason(Long turfId, LocalDate date,
			List<SlotReservation> activeReservations) {
		Map<Long, String> reasonByBlockId = slotBlockRepository.findByTurfIdAndBlockDateAndActiveTrue(turfId, date)
				.stream().collect(Collectors.toMap(SlotBlock::getId, AvailabilityService::blockReasonText, (a, b) -> a));

		Map<Integer, String> blocked = new HashMap<>();
		for (SlotReservation reservation : activeReservations) {
			ReservationSourceType source = reservation.getSourceType();
			if (source == ReservationSourceType.MANUAL_BLOCK) {
				blocked.put(reservation.getSlotIndex().intValue(),
						reasonByBlockId.getOrDefault(reservation.getSourceId(), "Maintenance"));
			} else if (source == ReservationSourceType.TOURNAMENT) {
				blocked.put(reservation.getSlotIndex().intValue(), "Tournament");
			}
		}
		return blocked;
	}

	/** Prefer the admin's free-text detail (Other) over the fixed category. */
	private static String blockReasonText(SlotBlock block) {
		String custom = block.getCustomReason();
		return custom != null && !custom.isBlank() ? custom : block.getReason();
	}

	/** Slot indices already occupied (active reservations) for a turf on a date. */
	@Transactional(readOnly = true)
	public Set<Integer> bookedIndices(Long turfId, LocalDate date) {
		return slotReservationRepository.findByTurfIdAndSlotDateAndStatus(turfId, date, ReservationStatus.ACTIVE)
				.stream().map(SlotReservation::getSlotIndex).map(Short::intValue)
				.collect(Collectors.toCollection(TreeSet::new));
	}

	@Transactional(readOnly = true)
	public AvailabilityResponse getAvailability(String slug, LocalDate date) {
		Turf turf = turfService.requireActiveTurf(slug);
		ArenaSettings settings = arenaSettingsService.get();

		List<SlotReservation> active = slotReservationRepository.findByTurfIdAndSlotDateAndStatus(turf.getId(), date,
				ReservationStatus.ACTIVE);
		// Every occupied slot (booking + block + tournament) is unavailable for
		// booking; the frontend colours them differently (red vs grey).
		Set<Integer> occupied = active.stream().map(SlotReservation::getSlotIndex).map(Short::intValue)
				.collect(Collectors.toCollection(TreeSet::new));

		Map<Integer, String> blocked = blockedIndicesWithReason(turf.getId(), date, active);

		List<String> bookedLabels = active.stream()
				.filter(r -> r.getSourceType() == ReservationSourceType.BOOKING).map(SlotReservation::getSlotIndex)
				.map(Short::intValue).distinct().sorted().map(SlotTimeUtil::startLabel).toList();

		Map<String, String> blockedLabels = new LinkedHashMap<>();
		blocked.keySet().stream().sorted()
				.forEach(index -> blockedLabels.put(SlotTimeUtil.startLabel(index), blocked.get(index)));

		Map<Integer, List<String>> availableStarts = new LinkedHashMap<>();
		int maxHours = settings.getMaxBookingHours();
		for (int hours = 1; hours <= maxHours; hours++) {
			availableStarts.put(hours, computeStarts(occupied, hours));
		}

		return AvailabilityResponse.builder().turfId(turf.getSlug()).date(date).bookedSlots(bookedLabels)
				.blockedSlots(blockedLabels).availableStarts(availableStarts)
				.pricePerHour(pricingService.resolveHourlyRate(turf.getId(), date))
				.weekend(in.maturfpark.util.DateTimeUtil.isWeekend(date)).build();
	}

	/**
	 * Validates that every slot in the requested range is free, else throws
	 * SLOT_UNAVAILABLE.
	 */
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
