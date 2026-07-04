package in.maturfpark.service;

import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.entity.TurfImage;
import in.maturfpark.domain.enums.PricingRuleType;
import in.maturfpark.domain.repository.TurfImageRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.mapper.TurfMapper;
import in.maturfpark.dto.response.TurfResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TurfService {

    private final TurfRepository turfRepository;
    private final TurfImageRepository turfImageRepository;
    private final PricingService pricingService;

    @Transactional(readOnly = true)
    public List<TurfResponse> listActive() {
        return turfRepository.findByActiveTrueOrderBySortOrderAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TurfResponse> listAll() {
        return turfRepository.findAllByOrderBySortOrderAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TurfResponse getBySlug(String slug) {
        Turf turf = turfRepository.findBySlugAndActiveTrue(slug)
                .orElseThrow(() -> new ApiException(ErrorCode.TURF_NOT_FOUND, "Turf not found: " + slug));
        return toResponse(turf);
    }

    /** Resolves an active turf entity by slug (used by booking/availability flows). */
    @Transactional(readOnly = true)
    public Turf requireActiveTurf(String slug) {
        return turfRepository.findBySlugAndActiveTrue(slug)
                .orElseThrow(() -> new ApiException(ErrorCode.TURF_NOT_FOUND, "Turf not found: " + slug));
    }

    private TurfResponse toResponse(Turf turf) {
        List<TurfImage> images = turfImageRepository.findByTurfIdOrderBySortOrderAsc(turf.getId());
        return TurfMapper.toResponse(
                turf,
                images,
                pricingService.rateForType(turf.getId(), PricingRuleType.WEEKDAY),
                pricingService.rateForType(turf.getId(), PricingRuleType.WEEKEND));
    }
}
