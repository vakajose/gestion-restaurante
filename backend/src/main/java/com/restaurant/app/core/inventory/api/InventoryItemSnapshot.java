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
    boolean isActive,
    String itemNature,
    boolean trackLots,
    boolean trackExpiration,
    String rotationPolicy
) {
    public InventoryItemSnapshot(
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
        this(id, code, name, unit, currentStock, minStock, baseUnitCost, lowStock, isActive, "RAW_MATERIAL", false, false, "NONE");
    }
}
