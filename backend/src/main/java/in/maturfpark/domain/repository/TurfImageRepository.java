package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.TurfImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TurfImageRepository extends JpaRepository<TurfImage, Long> {

    List<TurfImage> findByTurfIdOrderBySortOrderAsc(Long turfId);
}
