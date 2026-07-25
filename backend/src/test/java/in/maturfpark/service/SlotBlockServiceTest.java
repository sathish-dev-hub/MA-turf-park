package in.maturfpark.service;

import in.maturfpark.domain.entity.SlotBlock;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.repository.SlotBlockRepository;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.request.CreateSlotBlockRequest;
import in.maturfpark.dto.response.SlotBlockResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.support.TestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SlotBlockService")
class SlotBlockServiceTest {

    @Mock private SlotBlockRepository slotBlockRepository;
    @Mock private SlotReservationRepository slotReservationRepository;
    @Mock private SlotReservationCoordinator slotReservationCoordinator;
    @Mock private TurfRepository turfRepository;
    @Mock private TurfService turfService;
    @Mock private AvailabilityService availabilityService;
    @Mock private AuditService auditService;

    @InjectMocks
    private SlotBlockService slotBlockService;

    private CreateSlotBlockRequest request() {
        return new CreateSlotBlockRequest("football-5s", LocalDate.now().plusDays(1),
                5, 2, "Maintenance", null, "Turf re-lay");
    }

    @Test
    @DisplayName("createBlock reserves the slots, writes an audit entry and returns the mapped block")
    void createsBlock() {
        when(turfService.requireActiveTurf("football-5s")).thenReturn(TestFixtures.turf().build());
        when(slotBlockRepository.save(any(SlotBlock.class))).thenAnswer(inv -> {
            SlotBlock b = inv.getArgument(0);
            b.setId(50L);
            return b;
        });

        SlotBlockResponse response = slotBlockService.createBlock(request());

        assertThat(response.turfId()).isEqualTo("football-5s");
        assertThat(response.reason()).isEqualTo("Maintenance");
        assertThat(response.active()).isTrue();
        verify(slotReservationCoordinator).reserve(anyLong(), any(), anyInt(), anyInt(),
                org.mockito.ArgumentMatchers.eq(ReservationSourceType.MANUAL_BLOCK), anyLong(), anyString());
        verify(auditService).record(org.mockito.ArgumentMatchers.eq("SLOT_BLOCK_CREATE"), anyString(), anyLong(), any());
    }

    @Test
    @DisplayName("createBlock propagates SLOT_UNAVAILABLE and never persists")
    void rejectsUnavailableBlock() {
        when(turfService.requireActiveTurf("football-5s")).thenReturn(TestFixtures.turf().build());
        doThrow(new ApiException(ErrorCode.SLOT_UNAVAILABLE, "taken"))
                .when(availabilityService).assertRangeAvailable(anyLong(), any(), anyInt(), anyInt());

        assertThatThrownBy(() -> slotBlockService.createBlock(request()))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.SLOT_UNAVAILABLE);
        verify(slotBlockRepository, never()).save(any());
    }

    @Test
    @DisplayName("releaseBlock deactivates an active block and releases its reservations")
    void releasesActiveBlock() {
        SlotBlock block = SlotBlock.builder().id(50L).turfId(1L).blockDate(LocalDate.now().plusDays(1))
                .startSlotIndex((short) 5).durationHours((short) 2).reason("Maintenance").active(true).build();
        when(slotBlockRepository.findById(50L)).thenReturn(Optional.of(block));

        slotBlockService.releaseBlock(50L);

        assertThat(block.getActive()).isFalse();
        assertThat(block.getReleasedAt()).isNotNull();
        verify(slotReservationRepository).releaseBySource(ReservationSourceType.MANUAL_BLOCK, 50L);
        verify(auditService).record(org.mockito.ArgumentMatchers.eq("SLOT_BLOCK_RELEASE"), anyString(), anyLong(), any());
    }

    @Test
    @DisplayName("releaseBlock throws SLOT_BLOCK_NOT_FOUND for an unknown id")
    void releaseThrowsWhenMissing() {
        when(slotBlockRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> slotBlockService.releaseBlock(999L))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.SLOT_BLOCK_NOT_FOUND);
    }

    @Test
    @DisplayName("releaseBlock is a no-op for an already-inactive block")
    void releaseIsIdempotent() {
        SlotBlock block = SlotBlock.builder().id(50L).turfId(1L).blockDate(LocalDate.now())
                .startSlotIndex((short) 5).durationHours((short) 1).reason("x").active(false).build();
        when(slotBlockRepository.findById(50L)).thenReturn(Optional.of(block));

        slotBlockService.releaseBlock(50L);

        verify(slotReservationRepository, never()).releaseBySource(any(), anyLong());
        verify(slotBlockRepository, never()).save(any());
    }

    @Test
    @DisplayName("listActive maps active blocks with their turf slug")
    void listsActiveBlocks() {
        SlotBlock block = SlotBlock.builder().id(50L).turfId(1L).blockDate(LocalDate.now().plusDays(1))
                .startSlotIndex((short) 5).durationHours((short) 1).reason("Maintenance").active(true).build();
        when(slotBlockRepository.findByActiveTrueOrderByBlockDateDescIdDesc()).thenReturn(List.of(block));
        when(turfRepository.findById(1L)).thenReturn(Optional.of(TestFixtures.turf().build()));

        List<SlotBlockResponse> responses = slotBlockService.listActive();

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).turfId()).isEqualTo("football-5s");
    }
}
