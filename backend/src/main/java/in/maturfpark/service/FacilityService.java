package in.maturfpark.service;

import in.maturfpark.domain.repository.FacilityRepository;
import in.maturfpark.dto.response.FacilityResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FacilityService {

    private final FacilityRepository facilityRepository;

    @Transactional(readOnly = true)
    public List<FacilityResponse> listActive() {
        return facilityRepository.findByActiveTrueOrderBySortOrderAsc().stream()
                .map(f -> new FacilityResponse(f.getId(), f.getName(), f.getDescription(), f.getIconKey()))
                .toList();
    }
}
