package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.GalleryImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GalleryImageRepository extends JpaRepository<GalleryImage, Long> {

	List<GalleryImage> findByActiveTrueOrderBySortOrderAscIdDesc();

	List<GalleryImage> findAllByOrderBySortOrderAscIdDesc();

	long countByMediaId(Long mediaId);
}
