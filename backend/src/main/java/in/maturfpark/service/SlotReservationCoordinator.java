package in.maturfpark.service;

import in.maturfpark.domain.entity.SlotReservation;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.enums.ReservationStatus;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.util.SlotTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * Shared slot-reservation insert logic for anything that occupies slots
 * (bookings, manual blocks). Relies on the DB partial unique index
 * ({@code uq_slot_res_active}) to detect a lost race against a concurrent
 * reservation for the same turf/date/slot.
 */
@Service
@RequiredArgsConstructor
public class SlotReservationCoordinator {

	private final SlotReservationRepository slotReservationRepository;

	public void reserve(Long turfId, LocalDate date, int startIndex, int hours, ReservationSourceType sourceType,
			Long sourceId, String conflictMessage) {
		List<SlotReservation> reservations = SlotTimeUtil.occupiedIndices(startIndex, hours).stream()
				.map(index -> SlotReservation.builder().turfId(turfId).slotDate(date).slotIndex(index.shortValue())
						.sourceType(sourceType).sourceId(sourceId).status(ReservationStatus.ACTIVE).build())
				.toList();
		try {
			slotReservationRepository.saveAll(reservations);
			slotReservationRepository.flush();
		} catch (DataIntegrityViolationException ex) {
			throw new ApiException(ErrorCode.SLOT_UNAVAILABLE, conflictMessage);
		}
	}
}
