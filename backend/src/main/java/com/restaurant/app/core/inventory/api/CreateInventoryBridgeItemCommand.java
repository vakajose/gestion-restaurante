package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateInventoryBridgeItemCommand(
    UUID tenantId,
    UUID branchId,
    UUID legacyIngredientId,
    String suggestedCode,
    String name,
    String unit,
    BigDecimal minStock
) {
}
