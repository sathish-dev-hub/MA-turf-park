package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.Event;
import in.maturfpark.domain.enums.EventStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {

	List<Event> findAllByOrderByEventDateDescIdDesc();

	long countByPosterMediaIdOrBannerMediaId(Long posterMediaId, Long bannerMediaId);

	/** Published events currently within their display window, newest first. */
	@Query("""
			SELECT e FROM Event e
			WHERE e.status = :status
			  AND e.displayFrom <= :today
			  AND e.displayUntil >= :today
			ORDER BY e.eventDate ASC, e.id ASC
			""")
	List<Event> findActive(@Param("status") EventStatus status, @Param("today") LocalDate today);

	/** Published events whose display window has ended (candidates for expiry). */
	@Query("""
			SELECT e FROM Event e
			WHERE e.status = :status
			  AND e.displayUntil < :today
			""")
	List<Event> findExpirable(@Param("status") EventStatus status, @Param("today") LocalDate today);
}
