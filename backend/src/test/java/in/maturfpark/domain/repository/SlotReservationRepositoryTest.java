package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.SlotReservation;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.enums.ReservationStatus;
import in.maturfpark.support.AbstractRepositoryTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SlotReservationRepository (Postgres)")
class SlotReservationRepositoryTest extends AbstractRepositoryTest {

    private static final LocalDate DATE = LocalDate.now().plusDays(1);

    @Autowired private SlotReservationRepository repository;
    @Autowired private TestEntityManager em;

    private Long turfId;

    private Long persistTurf() {
        Turf turf = Turf.builder()
                .slug("football-5s-" + System.nanoTime()).name("Turf").sport("Football")
                .highlights(List.of("a")).rating(new BigDecimal("4.5")).reviewCount(1)
                .sortOrder(0).active(true).createdAt(OffsetDateTime.now()).updatedAt(OffsetDateTime.now())
                .build();
        return em.persistAndGetId(turf, Long.class);
    }

    private SlotReservation reservation(int slotIndex, ReservationStatus status, long sourceId) {
        return SlotReservation.builder()
                .turfId(turfId).slotDate(DATE).slotIndex((short) slotIndex)
                .sourceType(ReservationSourceType.BOOKING).sourceId(sourceId)
                .status(status).createdAt(OffsetDateTime.now())
                .build();
    }

    @Test
    @DisplayName("partial unique index rejects two ACTIVE reservations for the same slot")
    void rejectsDuplicateActiveReservation() {
        turfId = persistTurf();
        repository.saveAndFlush(reservation(5, ReservationStatus.ACTIVE, 1L));

        assertThatThrownBy(() -> repository.saveAndFlush(reservation(5, ReservationStatus.ACTIVE, 2L)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("partial unique index allows an ACTIVE and a RELEASED reservation on the same slot")
    void allowsActiveAndReleasedOnSameSlot() {
        turfId = persistTurf();
        repository.saveAndFlush(reservation(6, ReservationStatus.ACTIVE, 1L));

        SlotReservation released = repository.saveAndFlush(reservation(6, ReservationStatus.RELEASED, 2L));

        assertThat(released.getId()).isNotNull();
    }

    @Test
    @DisplayName("releaseBySource flips every ACTIVE reservation for a source to RELEASED")
    void releaseBySourceReleasesAll() {
        turfId = persistTurf();
        repository.saveAndFlush(reservation(5, ReservationStatus.ACTIVE, 100L));
        repository.saveAndFlush(reservation(6, ReservationStatus.ACTIVE, 100L));

        int released = repository.releaseBySource(ReservationSourceType.BOOKING, 100L);
        em.flush();
        em.clear();

        assertThat(released).isEqualTo(2);
        assertThat(repository.findByTurfIdAndSlotDateAndStatus(turfId, DATE, ReservationStatus.ACTIVE)).isEmpty();
    }

    @Test
    @DisplayName("findByTurfIdAndSlotDateAndStatus returns only matching active rows")
    void findsActiveReservations() {
        turfId = persistTurf();
        repository.saveAndFlush(reservation(5, ReservationStatus.ACTIVE, 1L));
        repository.saveAndFlush(reservation(7, ReservationStatus.RELEASED, 2L));

        List<SlotReservation> active =
                repository.findByTurfIdAndSlotDateAndStatus(turfId, DATE, ReservationStatus.ACTIVE);

        assertThat(active).extracting(SlotReservation::getSlotIndex).containsExactly((short) 5);
    }
}
