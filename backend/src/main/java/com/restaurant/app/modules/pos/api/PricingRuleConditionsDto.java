package com.restaurant.app.modules.pos.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PricingRuleConditionsDto(
    List<UUID> productIds,
    List<UUID> categoryIds,
    Integer minQuantity,
    BigDecimal minSubtotal
) {
    public PricingRuleConditionsDto {
        if (productIds == null) {
            productIds = List.of();
        }
        if (categoryIds == null) {
            categoryIds = List.of();
        }
    }
}
