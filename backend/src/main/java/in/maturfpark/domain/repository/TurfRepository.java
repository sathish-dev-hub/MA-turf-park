package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.Turf;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TurfRepository extends JpaRepository<Turf, Long> {

    Optional<Turf> findBySlug(String slug);

    Optional<Turf> findBySlugAndActiveTrue(String slug);

    List<Turf> findByActiveTrueOrderBySortOrderAsc();

    List<Turf> findAllByOrderBySortOrderAsc();
}
