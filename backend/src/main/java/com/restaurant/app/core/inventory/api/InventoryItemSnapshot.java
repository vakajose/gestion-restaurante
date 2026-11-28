package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryItemSnapshot(
    UUID id,
    String code,
    String name,
    String unit,
    BigDecimal currentStock,
    BigDecimal minStock,
    BigDecimal baseUnitCost,
    boolean lowStock,
    boolean isActive
) {
}
