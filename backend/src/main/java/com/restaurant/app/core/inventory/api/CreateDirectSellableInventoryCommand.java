package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateDirectSellableInventoryCommand(
    UUID tenantId,
    UUID branchId,
    UUID dishId,
    String suggestedCode,
    String name,
    String unit,
    BigDecimal initialStock,
    BigDecimal minStock,
    BigDecimal baseUnitCost
) {
}
