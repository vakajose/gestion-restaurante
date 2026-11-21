package com.restaurant.app.modules.pos.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PricingEvaluationResultDto(
    List<ApplicableRuleDto> applicableRules,
    BigDecimal totalSuggestedDiscount
) {
    public record ApplicableRuleDto(
        UUID ruleId,
        String ruleName,
        String ruleType,
        String targetScope,
        boolean autoApply,
        String discountType,
        BigDecimal discountValue,
        BigDecimal calculatedDiscountAmount,
        String message,
        List<UUID> matchedDishIds
    ) {
    }
}
