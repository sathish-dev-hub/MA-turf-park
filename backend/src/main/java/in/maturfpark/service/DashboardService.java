package in.maturfpark.service;

import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.domain.repository.BookingRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.response.DashboardStatsResponse;
import in.maturfpark.util.DateTimeUtil;
import in.maturfpark.util.SlotTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final List<BookingStatus> REVENUE_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final BookingRepository bookingRepository;
    private final TurfRepository turfRepository;
    private final AvailabilityService availabilityService;

    @Transactional(readOnly = true)
    public DashboardStatsResponse getStats() {
        LocalDate today = DateTimeUtil.today();

        long total = bookingRepository.count();
        long confirmed = bookingRepository.countByStatus(BookingStatus.CONFIRMED);
        long pending = bookingRepository.countByStatus(BookingStatus.PENDING);
        long cancelled = bookingRepository.countByStatus(BookingStatus.CANCELLED);

        List<Booking> todayBookings =
                bookingRepository.findByBookingDateAndStatusNot(today, BookingStatus.CANCELLED);
        BigDecimal todayRevenue = todayBookings.stream()
                .filter(b -> b.getStatus() != BookingStatus.REJECTED)
                .map(Booking::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Turf> activeTurfs = turfRepository.findByActiveTrueOrderBySortOrderAsc();
        int slotsPerTurf = SlotTimeUtil.LAST_INDEX - SlotTimeUtil.FIRST_INDEX + 1;
        long totalCapacity = (long) activeTurfs.size() * slotsPerTurf;
        long bookedToday = activeTurfs.stream()
                .mapToLong(t -> availabilityService.bookedIndices(t.getId(), today).size())
                .sum();
        long openSlots = Math.max(totalCapacity - bookedToday, 0);

        int confirmedPercent = total == 0 ? 0 : (int) Math.round((confirmed * 100.0) / total);

        return DashboardStatsResponse.builder()
                .totalBookings(total)
                .confirmed(confirmed)
                .pending(pending)
                .cancelled(cancelled)
                .todayRevenue(todayRevenue)
                .todayOpenSlots(openSlots)
                .confirmedPercent(confirmedPercent)
                .weeklyRevenue(buildWeeklyRevenue(today, activeTurfs))
                .build();
    }

    private DashboardStatsResponse.WeeklyRevenue buildWeeklyRevenue(LocalDate today, List<Turf> activeTurfs) {
        LocalDate weekStart = DateTimeUtil.weekStart(today);
        LocalDate weekEnd = weekStart.plusDays(6);

        List<DashboardStatsResponse.DayRevenue> byDay =
                bookingRepository.aggregateDailyRevenue(REVENUE_STATUSES, weekStart, weekEnd).stream()
                        .map(row -> DashboardStatsResponse.DayRevenue.builder()
                                .date(row.getBookingDate())
                                .revenue(row.getRevenue())
                                .bookingCount(row.getBookingCount())
                                .build())
                        .toList();

        BigDecimal total = byDay.stream()
                .map(DashboardStatsResponse.DayRevenue::revenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<Long, Turf> turfMap = turfRepository.findAll().stream()
                .collect(Collectors.toMap(Turf::getId, Function.identity()));

        List<DashboardStatsResponse.TurfRevenue> byTurf =
                bookingRepository.aggregateTurfRevenue(REVENUE_STATUSES, weekStart, weekEnd).stream()
                        .map(row -> {
                            Turf turf = turfMap.get(row.getTurfId());
                            return DashboardStatsResponse.TurfRevenue.builder()
                                    .turfId(turf != null ? turf.getSlug() : String.valueOf(row.getTurfId()))
                                    .turfName(turf != null ? turf.getName() : null)
                                    .revenue(row.getRevenue())
                                    .hours(row.getHours())
                                    .build();
                        })
                        .toList();

        return DashboardStatsResponse.WeeklyRevenue.builder()
                .weekStart(weekStart)
                .weekEnd(weekEnd)
                .totalRevenue(total)
                .byDay(byDay)
                .byTurf(byTurf)
                .build();
    }
}
