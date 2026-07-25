package in.maturfpark.service;

import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.PricingRuleType;
import in.maturfpark.domain.repository.TurfImageRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.response.TurfResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.support.TestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TurfService")
class TurfServiceTest {

    @Mock private TurfRepository turfRepository;
    @Mock private TurfImageRepository turfImageRepository;
    @Mock private PricingService pricingService;

    @InjectMocks
    private TurfService turfService;

    @org.junit.jupiter.api.BeforeEach
    void stubImagesAndRates() {
        when(turfImageRepository.findByTurfIdOrderBySortOrderAsc(anyLong())).thenReturn(List.of());
        when(pricingService.rateForType(anyLong(), eq(PricingRuleType.WEEKDAY))).thenReturn(TestFixtures.WEEKDAY_RATE);
        when(pricingService.rateForType(anyLong(), eq(PricingRuleType.WEEKEND))).thenReturn(new java.math.BigDecimal("1000.00"));
    }

    @Test
    @DisplayName("listActive returns mapped active turfs with weekday/weekend rates")
    void listActiveMapsTurfs() {
        when(turfRepository.findByActiveTrueOrderBySortOrderAsc()).thenReturn(List.of(TestFixtures.turf().build()));

        List<TurfResponse> responses = turfService.listActive();

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).slug()).isEqualTo("football-5s");
        assertThat(responses.get(0).priceWeekday()).isEqualByComparingTo("800.00");
        assertThat(responses.get(0).priceWeekend()).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("getBySlug returns the mapped turf when active")
    void getBySlugReturnsTurf() {
        when(turfRepository.findBySlugAndActiveTrue("football-5s")).thenReturn(Optional.of(TestFixtures.turf().build()));

        TurfResponse response = turfService.getBySlug("football-5s");

        assertThat(response.name()).isEqualTo("Football 5s Arena");
    }

    @Test
    @DisplayName("getBySlug throws TURF_NOT_FOUND for an unknown/inactive slug")
    void getBySlugThrowsWhenMissing() {
        when(turfRepository.findBySlugAndActiveTrue("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> turfService.getBySlug("ghost"))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.TURF_NOT_FOUND);
    }

    @Test
    @DisplayName("requireActiveTurf returns the entity when found")
    void requireActiveTurfReturnsEntity() {
        Turf turf = TestFixtures.turf().build();
        when(turfRepository.findBySlugAndActiveTrue("football-5s")).thenReturn(Optional.of(turf));

        assertThat(turfService.requireActiveTurf("football-5s")).isSameAs(turf);
    }

    @Test
    @DisplayName("requireActiveTurf throws TURF_NOT_FOUND when missing")
    void requireActiveTurfThrowsWhenMissing() {
        when(turfRepository.findBySlugAndActiveTrue("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> turfService.requireActiveTurf("ghost"))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.TURF_NOT_FOUND);
    }
}
