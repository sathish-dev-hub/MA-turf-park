package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long>,
        JpaSpecificationExecutor<Booking> {

    Optional<Booking> findByBookingCode(String bookingCode);

    boolean existsByBookingCode(String bookingCode);

    List<Booking> findByBookingDateAndStatusNot(LocalDate bookingDate, BookingStatus status);

    List<Booking> findByCustomerMobileOrderByBookingDateDescStartSlotIndexDesc(String customerMobile);

    long countByStatus(BookingStatus status);

    @Query("""
            SELECT b.bookingDate AS bookingDate,
                   COALESCE(SUM(b.totalAmount), 0) AS revenue,
                   COUNT(b) AS bookingCount
            FROM Booking b
            WHERE b.status IN :statuses
              AND b.bookingDate BETWEEN :start AND :end
            GROUP BY b.bookingDate
            ORDER BY b.bookingDate
            """)
    List<DailyRevenueRow> aggregateDailyRevenue(@Param("statuses") List<BookingStatus> statuses,
                                                @Param("start") LocalDate start,
                                                @Param("end") LocalDate end);

    @Query("""
            SELECT b.turfId AS turfId,
                   COALESCE(SUM(b.totalAmount), 0) AS revenue,
                   COALESCE(SUM(b.durationHours), 0) AS hours
            FROM Booking b
            WHERE b.status IN :statuses
              AND b.bookingDate BETWEEN :start AND :end
            GROUP BY b.turfId
            """)
    List<TurfRevenueRow> aggregateTurfRevenue(@Param("statuses") List<BookingStatus> statuses,
                                              @Param("start") LocalDate start,
                                              @Param("end") LocalDate end);

    interface DailyRevenueRow {
        LocalDate getBookingDate();
        java.math.BigDecimal getRevenue();
        long getBookingCount();
    }

    interface TurfRevenueRow {
        Long getTurfId();
        java.math.BigDecimal getRevenue();
        long getHours();
    }
}
