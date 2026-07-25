package in.maturfpark.service;

import in.maturfpark.domain.entity.SlotBlock;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.repository.SlotBlockRepository;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.request.CreateSlotBlockRequest;
import in.maturfpark.dto.response.SlotBlockResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.SecurityUtil;
import in.maturfpark.util.SlotTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SlotBlockService {

    private final SlotBlockRepository slotBlockRepository;
    private final SlotReservationRepository slotReservationRepository;
    private final SlotReservationCoordinator slotReservationCoordinator;
    private final TurfRepository turfRepository;
    private final TurfService turfService;
    private final AvailabilityService availabilityService;
    private final AuditService auditService;

    @Transactional
    public SlotBlockResponse createBlock(CreateSlotBlockRequest request) {
        Turf turf = turfService.requireActiveTurf(request.turfId());
        int startIndex = request.startSlotIndex();
        int hours = request.hours();

        availabilityService.assertRangeAvailable(turf.getId(), request.date(), startIndex, hours);

        SlotBlock block = SlotBlock.builder()
                .turfId(turf.getId())
                .blockDate(request.date())
                .startSlotIndex((short) startIndex)
                .durationHours((short) hours)
                .reason(request.reason())
                .customReason(request.customReason())
                .notes(request.notes())
                .createdBy(SecurityUtil.currentAdminId())
                .active(true)
                .build();
        block = slotBlockRepository.save(block);

        persistReservations(turf.getId(), block, startIndex, hours);
        auditService.record("SLOT_BLOCK_CREATE", "SlotBlock", block.getId(),
                Map.of("turf", turf.getSlug(), "date", request.date().toString()));

        return toResponse(block, turf.getSlug());
    }

    @Transactional(readOnly = true)
    public List<SlotBlockResponse> listActive() {
        return slotBlockRepository.findByActiveTrueOrderByBlockDateDescIdDesc().stream()
                .map(block -> toResponse(block,
                        turfRepository.findById(block.getTurfId()).map(Turf::getSlug).orElse(null)))
                .toList();
    }

    @Transactional
    public void releaseBlock(Long blockId) {
        SlotBlock block = slotBlockRepository.findById(blockId)
                .orElseThrow(() -> new ApiException(ErrorCode.SLOT_BLOCK_NOT_FOUND, "Slot block not found: " + blockId));
        if (Boolean.TRUE.equals(block.getActive())) {
            block.setActive(false);
            block.setReleasedAt(OffsetDateTime.now());
            slotReservationRepository.releaseBySource(ReservationSourceType.MANUAL_BLOCK, block.getId());
            slotBlockRepository.save(block);
            auditService.record("SLOT_BLOCK_RELEASE", "SlotBlock", block.getId(), Map.of());
        }
    }

    private void persistReservations(Long turfId, SlotBlock block, int startIndex, int hours) {
        slotReservationCoordinator.reserve(turfId, block.getBlockDate(), startIndex, hours,
                ReservationSourceType.MANUAL_BLOCK, block.getId(),
                "One or more slots are already reserved and cannot be blocked.");
    }

    private SlotBlockResponse toResponse(SlotBlock block, String turfSlug) {
        return SlotBlockResponse.builder()
                .id(block.getId())
                .turfId(turfSlug)
                .date(block.getBlockDate())
                .startSlotIndex(block.getStartSlotIndex())
                .hours(block.getDurationHours())
                .timeRange(SlotTimeUtil.rangeLabel(block.getStartSlotIndex(), block.getDurationHours()))
                .reason(block.getReason())
                .customReason(block.getCustomReason())
                .notes(block.getNotes())
                .active(block.getActive())
                .createdBy(block.getCreatedBy())
                .createdAt(block.getCreatedAt())
                .build();
    }
}
