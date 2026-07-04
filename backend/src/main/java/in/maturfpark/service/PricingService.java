package in.maturfpark.service;

import in.maturfpark.domain.entity.PricingRule;
import in.maturfpark.domain.enums.PricingRuleType;
import in.maturfpark.domain.repository.PricingRuleRepository;
import in.maturfpark.util.DateTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PricingService {

    private static final BigDecimal FALLBACK_WEEKDAY = new BigDecimal("800.00");
    private static final BigDecimal FALLBACK_WEEKEND = new BigDecimal("1000.00");

    private final PricingRuleRepository pricingRuleRepository;

    /** Resolves the effective hourly rate for a turf on a given date. */
    @Transactional(readOnly = true)
    public BigDecimal resolveHourlyRate(Long turfId, LocalDate date) {
        List<PricingRule> rules = pricingRuleRepository.findByActiveTrue();
        PricingRuleType baseType = DateTimeUtil.isWeekend(date)
                ? PricingRuleType.WEEKEND : PricingRuleType.WEEKDAY;

        return rules.stream()
                .filter(rule -> appliesToTurf(rule, turfId))
                .filter(rule -> appliesToDate(rule, date, baseType))
                .max(Comparator
                        .comparingInt((PricingRule rule) -> rule.getRuleType() == PricingRuleType.DATE_OVERRIDE ? 1 : 0)
                        .thenComparingInt(rule -> rule.getTurfId() != null ? 1 : 0)
                        .thenComparingInt(PricingRule::getPriority))
                .map(PricingRule::getHourlyRate)
                .orElseGet(() -> baseType == PricingRuleType.WEEKEND ? FALLBACK_WEEKEND : FALLBACK_WEEKDAY);
    }

    /** Rate for a base rule type (used for turf catalog display of weekday/weekend prices). */
    @Transactional(readOnly = true)
    public BigDecimal rateForType(Long turfId, PricingRuleType type) {
        List<PricingRule> rules = pricingRuleRepository.findByActiveTrue();
        return rules.stream()
                .filter(rule -> rule.getRuleType() == type)
                .filter(rule -> appliesToTurf(rule, turfId))
                .max(Comparator
                        .comparingInt((PricingRule rule) -> rule.getTurfId() != null ? 1 : 0)
                        .thenComparingInt(PricingRule::getPriority))
                .map(PricingRule::getHourlyRate)
                .orElseGet(() -> type == PricingRuleType.WEEKEND ? FALLBACK_WEEKEND : FALLBACK_WEEKDAY);
    }

    private boolean appliesToTurf(PricingRule rule, Long turfId) {
        return rule.getTurfId() == null || rule.getTurfId().equals(turfId);
    }

    private boolean appliesToDate(PricingRule rule, LocalDate date, PricingRuleType baseType) {
        if (rule.getRuleType() == PricingRuleType.DATE_OVERRIDE) {
            return date.equals(rule.getEffectiveDate());
        }
        return rule.getRuleType() == baseType;
    }
}
