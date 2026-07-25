package in.maturfpark.service;

import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.domain.repository.BookingRepository;
import in.maturfpark.domain.repository.BookingRepository.DailyRevenueRow;
import in.maturfpark.domain.repository.BookingRepository.TurfRevenueRow;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.response.DashboardStatsResponse;
import in.maturfpark.support.TestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("DashboardService")
class DashboardServiceTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private TurfRepository turfRepository;
    @Mock private AvailabilityService availabilityService;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    @DisplayName("aggregates counts, today's revenue, open slots and weekly revenue")
    void aggregatesStats() {
        when(bookingRepository.count()).thenReturn(10L);
        when(bookingRepository.countByStatus(BookingStatus.CONFIRMED)).thenReturn(6L);
        when(bookingRepository.countByStatus(BookingStatus.PENDING)).thenReturn(2L);
        when(bookingRepository.countByStatus(BookingStatus.CANCELLED)).thenReturn(1L);

        Booking todayBooking = TestFixtures.booking()
                .status(BookingStatus.CONFIRMED).totalAmount(new BigDecimal("800.00")).build();
        when(bookingRepository.findByBookingDateAndStatusNot(any(), eq(BookingStatus.CANCELLED)))
                .thenReturn(List.of(todayBooking));

        when(turfRepository.findByActiveTrueOrderBySortOrderAsc()).thenReturn(List.of(TestFixtures.turf().build()));
        when(turfRepository.findAll()).thenReturn(List.of(TestFixtures.turf().build()));
        when(availabilityService.bookedIndices(anyLong(), any())).thenReturn(Set.of(0, 1, 2)); // 3 of 16

        DailyRevenueRow dailyRow = mock(DailyRevenueRow.class);
        when(dailyRow.getBookingDate()).thenReturn(LocalDate.now());
        when(dailyRow.getRevenue()).thenReturn(new BigDecimal("800.00"));
        when(dailyRow.getBookingCount()).thenReturn(1L);
        when(bookingRepository.aggregateDailyRevenue(any(), any(), any())).thenReturn(List.of(dailyRow));

        TurfRevenueRow turfRow = mock(TurfRevenueRow.class);
        when(turfRow.getTurfId()).thenReturn(1L);
        when(turfRow.getRevenue()).thenReturn(new BigDecimal("800.00"));
        when(turfRow.getHours()).thenReturn(1L);
        when(bookingRepository.aggregateTurfRevenue(any(), any(), any())).thenReturn(List.of(turfRow));

        DashboardStatsResponse stats = dashboardService.getStats();

        assertThat(stats.totalBookings()).isEqualTo(10);
        assertThat(stats.confirmed()).isEqualTo(6);
        assertThat(stats.pending()).isEqualTo(2);
        assertThat(stats.cancelled()).isEqualTo(1);
        assertThat(stats.todayRevenue()).isEqualByComparingTo("800.00");
        assertThat(stats.confirmedPercent()).isEqualTo(60); // round(6*100/10)
        assertThat(stats.todayOpenSlots()).isEqualTo(13); // 16 capacity - 3 booked
        assertThat(stats.weeklyRevenue()).isNotNull();
        assertThat(stats.weeklyRevenue().byDay()).hasSize(1);
        assertThat(stats.weeklyRevenue().byTurf()).hasSize(1);
        assertThat(stats.weeklyRevenue().byTurf().get(0).turfName()).isEqualTo("Football 5s Arena");
    }

    @Test
    @DisplayName("confirmedPercent is 0 and revenue empty when there are no bookings")
    void handlesEmptyState() {
        when(bookingRepository.count()).thenReturn(0L);
        when(bookingRepository.countByStatus(any())).thenReturn(0L);
        when(bookingRepository.findByBookingDateAndStatusNot(any(), any())).thenReturn(List.of());
        when(turfRepository.findByActiveTrueOrderBySortOrderAsc()).thenReturn(List.of());
        when(turfRepository.findAll()).thenReturn(List.of());
        when(bookingRepository.aggregateDailyRevenue(any(), any(), any())).thenReturn(List.of());
        when(bookingRepository.aggregateTurfRevenue(any(), any(), any())).thenReturn(List.of());

        DashboardStatsResponse stats = dashboardService.getStats();

        assertThat(stats.totalBookings()).isZero();
        assertThat(stats.confirmedPercent()).isZero();
        assertThat(stats.todayOpenSlots()).isZero();
        assertThat(stats.todayRevenue()).isEqualByComparingTo("0");
    }
}
