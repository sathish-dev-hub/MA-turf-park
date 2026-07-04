package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.SlotBlock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface SlotBlockRepository extends JpaRepository<SlotBlock, Long> {

    List<SlotBlock> findByActiveTrueOrderByBlockDateDescIdDesc();

    List<SlotBlock> findByTurfIdAndBlockDateAndActiveTrue(Long turfId, LocalDate blockDate);
}
