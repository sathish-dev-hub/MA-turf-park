package in.maturfpark.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Builder
public record DashboardStatsResponse(
        long totalBookings,
        long confirmed,
        long pending,
        long cancelled,
        BigDecimal todayRevenue,
        long todayOpenSlots,
        int confirmedPercent,
        WeeklyRevenue weeklyRevenue
) {

    @Builder
    public record WeeklyRevenue(
            LocalDate weekStart,
            LocalDate weekEnd,
            BigDecimal totalRevenue,
            List<DayRevenue> byDay,
            List<TurfRevenue> byTurf
    ) {
    }

    @Builder
    public record DayRevenue(
            LocalDate date,
            BigDecimal revenue,
            long bookingCount
    ) {
    }

    @Builder
    public record TurfRevenue(
            String turfId,
            String turfName,
            BigDecimal revenue,
            long hours
    ) {
    }
}
