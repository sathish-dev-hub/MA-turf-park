package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.SlotReservation;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface SlotReservationRepository extends JpaRepository<SlotReservation, Long> {

    List<SlotReservation> findByTurfIdAndSlotDateAndStatus(
            Long turfId, LocalDate slotDate, ReservationStatus status);

    @Modifying
    @Query("""
            UPDATE SlotReservation r
            SET r.status = in.maturfpark.domain.enums.ReservationStatus.RELEASED
            WHERE r.sourceType = :sourceType
              AND r.sourceId = :sourceId
              AND r.status = in.maturfpark.domain.enums.ReservationStatus.ACTIVE
            """)
    int releaseBySource(@Param("sourceType") ReservationSourceType sourceType,
                        @Param("sourceId") Long sourceId);
}
