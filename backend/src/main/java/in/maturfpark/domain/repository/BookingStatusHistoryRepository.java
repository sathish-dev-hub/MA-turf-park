package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.BookingStatusHistory;
import in.maturfpark.domain.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingStatusHistoryRepository extends JpaRepository<BookingStatusHistory, Long> {

	List<BookingStatusHistory> findByBookingIdOrderByChangedAtAsc(Long bookingId);

	java.util.Optional<BookingStatusHistory> findTopByBookingIdOrderByChangedAtDesc(Long bookingId);

	List<BookingStatusHistory> findByBookingIdInAndToStatusOrderByChangedAtDesc(List<Long> bookingIds,
			BookingStatus toStatus);
}
