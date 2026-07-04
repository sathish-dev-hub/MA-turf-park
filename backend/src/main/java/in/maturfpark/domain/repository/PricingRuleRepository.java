package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.PricingRule;
import in.maturfpark.domain.enums.PricingRuleType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PricingRuleRepository extends JpaRepository<PricingRule, Long> {

    List<PricingRule> findByActiveTrue();

    List<PricingRule> findByActiveTrueAndRuleTypeAndEffectiveDate(
            PricingRuleType ruleType, LocalDate effectiveDate);
}
