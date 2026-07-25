package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.BookingSource;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.domain.enums.PaymentStatus;
import in.maturfpark.support.AbstractRepositoryTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("BookingRepository (Postgres)")
class BookingRepositoryTest extends AbstractRepositoryTest {

    private static final LocalDate DATE = LocalDate.now().plusDays(1);

    @Autowired private BookingRepository repository;
    @Autowired private TestEntityManager em;

    private Long persistTurf() {
        Turf turf = Turf.builder()
                .slug("turf-" + System.nanoTime()).name("Turf").sport("Football")
                .highlights(List.of("a")).rating(new BigDecimal("4.5")).reviewCount(1)
                .sortOrder(0).active(true).createdAt(OffsetDateTime.now()).updatedAt(OffsetDateTime.now())
                .build();
        return em.persistAndGetId(turf, Long.class);
    }

    private Booking booking(Long turfId, String code, BookingStatus status, BigDecimal amount) {
        return Booking.builder()
                .bookingCode(code).turfId(turfId).customerName("Player").customerMobile("9876543210")
                .bookingDate(DATE).startSlotIndex((short) 5).durationHours((short) 1)
                .hourlyRate(new BigDecimal("800.00")).totalAmount(amount)
                .status(status).paymentStatus(PaymentStatus.UNPAID).source(BookingSource.WEB)
                .version(0).build();
    }

    @Test
    @DisplayName("findByBookingCode / existsByBookingCode resolve a persisted code")
    void findsByBookingCode() {
        Long turfId = persistTurf();
        repository.saveAndFlush(booking(turfId, "BK-999999", BookingStatus.PENDING, new BigDecimal("800.00")));

        assertThat(repository.existsByBookingCode("BK-999999")).isTrue();
        assertThat(repository.existsByBookingCode("BK-000000")).isFalse();
        assertThat(repository.findByBookingCode("BK-999999")).isPresent();
    }

    @Test
    @DisplayName("unique constraint rejects a duplicate booking code")
    void rejectsDuplicateBookingCode() {
        Long turfId = persistTurf();
        repository.saveAndFlush(booking(turfId, "BK-555555", BookingStatus.PENDING, new BigDecimal("800.00")));

        assertThatThrownBy(() -> repository.saveAndFlush(
                booking(turfId, "BK-555555", BookingStatus.PENDING, new BigDecimal("800.00"))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("foreign key rejects a booking referencing a non-existent customer (V19 FK)")
    void rejectsUnknownCustomerFk() {
        Long turfId = persistTurf();
        Booking orphan = booking(turfId, "BK-777777", BookingStatus.PENDING, new BigDecimal("800.00"));
        orphan.setCustomerId(999_999L); // no such user row

        assertThatThrownBy(() -> repository.saveAndFlush(orphan))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("@Version triggers an optimistic-lock failure on a stale update")
    void optimisticLockOnStaleUpdate() {
        Long turfId = persistTurf();
        Booking saved = repository.saveAndFlush(
                booking(turfId, "BK-111111", BookingStatus.PENDING, new BigDecimal("800.00")));
        Long id = saved.getId();

        // Detach the first copy, then bump the DB version through a fresh managed copy.
        em.detach(saved);
        Booking fresh = repository.findById(id).orElseThrow();
        fresh.setStatus(BookingStatus.CONFIRMED);
        repository.saveAndFlush(fresh); // DB version -> 1

        // The stale copy still holds version 0 -> conflict on merge.
        saved.setStatus(BookingStatus.CANCELLED);
        assertThatThrownBy(() -> repository.saveAndFlush(saved))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    @DisplayName("aggregateDailyRevenue sums revenue and counts for the requested statuses")
    void aggregatesDailyRevenue() {
        Long turfId = persistTurf();
        repository.saveAndFlush(booking(turfId, "BK-200001", BookingStatus.CONFIRMED, new BigDecimal("800.00")));
        repository.saveAndFlush(booking(turfId, "BK-200002", BookingStatus.CONFIRMED, new BigDecimal("1000.00")));
        repository.saveAndFlush(booking(turfId, "BK-200003", BookingStatus.CANCELLED, new BigDecimal("800.00")));
        em.flush();

        List<BookingRepository.DailyRevenueRow> rows =
                repository.aggregateDailyRevenue(List.of(BookingStatus.CONFIRMED), DATE, DATE);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getRevenue()).isEqualByComparingTo("1800.00");
        assertThat(rows.get(0).getBookingCount()).isEqualTo(2L);
    }
}
