package com.restaurant.app.modules.pos.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EvaluatePricingRequest(
    UUID branchId,
    List<ItemToEvaluate> items,
    BigDecimal subtotal
) {
    public record ItemToEvaluate(
        UUID dishId,
        UUID categoryId,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal
    ) {
    }
}
