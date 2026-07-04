package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.Facility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FacilityRepository extends JpaRepository<Facility, Long> {

    List<Facility> findByActiveTrueOrderBySortOrderAsc();
}
