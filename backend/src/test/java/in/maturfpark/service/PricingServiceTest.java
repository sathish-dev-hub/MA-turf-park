package in.maturfpark.service;

import in.maturfpark.domain.entity.PricingRule;
import in.maturfpark.domain.enums.PricingRuleType;
import in.maturfpark.domain.repository.PricingRuleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PricingService")
class PricingServiceTest {

    private static final LocalDate WEEKDAY = LocalDate.parse("2026-07-20"); // Monday
    private static final LocalDate WEEKEND = LocalDate.parse("2026-07-18"); // Saturday
    private static final Long TURF_ID = 1L;

    @Mock
    private PricingRuleRepository pricingRuleRepository;

    @InjectMocks
    private PricingService pricingService;

    private static PricingRule rule(PricingRuleType type, Long turfId, String rate, int priority, LocalDate date) {
        return PricingRule.builder()
                .ruleType(type)
                .turfId(turfId)
                .hourlyRate(new BigDecimal(rate))
                .priority(priority)
                .effectiveDate(date)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("falls back to 800 on a weekday when no rules exist")
    void weekdayFallback() {
        when(pricingRuleRepository.findByActiveTrue()).thenReturn(List.of());

        assertThat(pricingService.resolveHourlyRate(TURF_ID, WEEKDAY))
                .isEqualByComparingTo("800.00");
    }

    @Test
    @DisplayName("falls back to 1000 on a weekend when no rules exist")
    void weekendFallback() {
        when(pricingRuleRepository.findByActiveTrue()).thenReturn(List.of());

        assertThat(pricingService.resolveHourlyRate(TURF_ID, WEEKEND))
                .isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("uses the active WEEKDAY rule rate on a weekday")
    void usesWeekdayRule() {
        when(pricingRuleRepository.findByActiveTrue())
                .thenReturn(List.of(rule(PricingRuleType.WEEKDAY, null, "900", 0, null)));

        assertThat(pricingService.resolveHourlyRate(TURF_ID, WEEKDAY))
                .isEqualByComparingTo("900");
    }

    @Test
    @DisplayName("a DATE_OVERRIDE rule wins over the base weekday rule for that date")
    void dateOverrideWins() {
        when(pricingRuleRepository.findByActiveTrue()).thenReturn(List.of(
                rule(PricingRuleType.WEEKDAY, null, "900", 5, null),
                rule(PricingRuleType.DATE_OVERRIDE, null, "1500", 0, WEEKDAY)));

        assertThat(pricingService.resolveHourlyRate(TURF_ID, WEEKDAY))
                .isEqualByComparingTo("1500");
    }

    @Test
    @DisplayName("a turf-specific rule wins over a global rule of the same type")
    void turfSpecificWinsOverGlobal() {
        when(pricingRuleRepository.findByActiveTrue()).thenReturn(List.of(
                rule(PricingRuleType.WEEKDAY, null, "900", 10, null),
                rule(PricingRuleType.WEEKDAY, TURF_ID, "950", 0, null)));

        assertThat(pricingService.resolveHourlyRate(TURF_ID, WEEKDAY))
                .isEqualByComparingTo("950");
    }

    @Test
    @DisplayName("a DATE_OVERRIDE for a different date is ignored")
    void dateOverrideForOtherDateIgnored() {
        when(pricingRuleRepository.findByActiveTrue()).thenReturn(List.of(
                rule(PricingRuleType.WEEKDAY, null, "900", 0, null),
                rule(PricingRuleType.DATE_OVERRIDE, null, "1500", 0, WEEKDAY.plusDays(3))));

        assertThat(pricingService.resolveHourlyRate(TURF_ID, WEEKDAY))
                .isEqualByComparingTo("900");
    }

    @Test
    @DisplayName("rateForType returns the matching weekend rule rate")
    void rateForTypeReturnsWeekendRule() {
        when(pricingRuleRepository.findByActiveTrue())
                .thenReturn(List.of(rule(PricingRuleType.WEEKEND, null, "1100", 0, null)));

        assertThat(pricingService.rateForType(TURF_ID, PricingRuleType.WEEKEND))
                .isEqualByComparingTo("1100");
    }

    @Test
    @DisplayName("rateForType falls back when no rule of that type exists")
    void rateForTypeFallback() {
        when(pricingRuleRepository.findByActiveTrue()).thenReturn(List.of());

        assertThat(pricingService.rateForType(TURF_ID, PricingRuleType.WEEKDAY))
                .isEqualByComparingTo("800.00");
    }
}
