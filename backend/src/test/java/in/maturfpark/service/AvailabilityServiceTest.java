package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.domain.entity.SlotReservation;
import in.maturfpark.domain.enums.ReservationStatus;
import in.maturfpark.domain.repository.SlotBlockRepository;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.dto.response.AvailabilityResponse;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AvailabilityService")
class AvailabilityServiceTest {

    private static final LocalDate DATE = LocalDate.now().plusDays(1);

    @Mock private SlotReservationRepository slotReservationRepository;
    @Mock private SlotBlockRepository slotBlockRepository;
    @Mock private TurfService turfService;
    @Mock private PricingService pricingService;
    @Mock private ArenaSettingsService arenaSettingsService;

    @InjectMocks
    private AvailabilityService availabilityService;

    private void reservationsAt(int... indices) {
        List<SlotReservation> reservations = java.util.Arrays.stream(indices)
                .mapToObj(i -> TestFixtures.reservation().slotIndex((short) i).build())
                .toList();
        when(slotReservationRepository.findByTurfIdAndSlotDateAndStatus(anyLong(), any(), eq(ReservationStatus.ACTIVE)))
                .thenReturn(reservations);
    }

    @Test
    @DisplayName("bookedIndices returns the set of occupied slot indices")
    void bookedIndicesReturnsSet() {
        reservationsAt(5, 6, 10);

        Set<Integer> booked = availabilityService.bookedIndices(1L, DATE);

        assertThat(booked).containsExactlyInAnyOrder(5, 6, 10);
    }

    @Test
    @DisplayName("assertRangeAvailable passes when every requested slot is free")
    void passesWhenFree() {
        reservationsAt(); // none booked

        assertThatCode(() -> availabilityService.assertRangeAvailable(1L, DATE, 5, 2))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("assertRangeAvailable throws SLOT_OUT_OF_RANGE when the range exceeds open hours")
    void throwsWhenOutOfRange() {
        assertThatThrownBy(() -> availabilityService.assertRangeAvailable(1L, DATE, 15, 2))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.SLOT_OUT_OF_RANGE);
    }

    @Test
    @DisplayName("assertRangeAvailable throws SLOT_UNAVAILABLE when a requested slot is taken")
    void throwsWhenSlotTaken() {
        reservationsAt(6); // requesting 5..6 collides at 6

        assertThatThrownBy(() -> availabilityService.assertRangeAvailable(1L, DATE, 5, 2))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.SLOT_UNAVAILABLE);
    }

    @Test
    @DisplayName("getAvailability returns booked labels, price and per-duration start options")
    void getAvailabilityBuildsResponse() {
        when(turfService.requireActiveTurf("football-5s")).thenReturn(TestFixtures.turf().build());
        when(arenaSettingsService.get()).thenReturn(
                ArenaSettings.builder().id((short) 1).maxBookingHours((short) 4).build());
        when(pricingService.resolveHourlyRate(anyLong(), any())).thenReturn(TestFixtures.WEEKDAY_RATE);
        reservationsAt(0); // 06:00 AM taken

        AvailabilityResponse response = availabilityService.getAvailability("football-5s", DATE);

        assertThat(response.turfId()).isEqualTo("football-5s");
        assertThat(response.pricePerHour()).isEqualByComparingTo("800.00");
        assertThat(response.bookedSlots()).contains("06:00 AM");
        assertThat(response.availableStarts()).containsKeys(1, 2, 3, 4);
        assertThat(response.availableStarts().get(1)).doesNotContain("06:00 AM");
    }
}
