package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.NotificationLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    Page<NotificationLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
