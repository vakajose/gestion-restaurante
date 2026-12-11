package com.restaurant.app.modules.catalog.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record IngredientDto(
    UUID id,
    UUID tenantId,
    String name,
    String unitOfMeasure,
    BigDecimal minStockAlert,
    UUID inventoryItemId,
    boolean linkedToInventory,
    Instant createdAt,
    String inventoryCode,
    BigDecimal currentStock,
    BigDecimal inventoryMinStock,
    BigDecimal baseUnitCost,
    Boolean lowStock,
    boolean isActive
) {
    public IngredientDto(
        UUID id,
        UUID tenantId,
        String name,
        String unitOfMeasure,
        BigDecimal minStockAlert,
        UUID inventoryItemId,
        boolean linkedToInventory,
        Instant createdAt,
        String inventoryCode,
        BigDecimal currentStock,
        BigDecimal inventoryMinStock,
        BigDecimal baseUnitCost,
        Boolean lowStock
    ) {
        this(id, tenantId, name, unitOfMeasure, minStockAlert, inventoryItemId, linkedToInventory, createdAt, inventoryCode, currentStock, inventoryMinStock, baseUnitCost, lowStock, true);
    }

    public IngredientDto(
        UUID id,
        UUID tenantId,
        String name,
        String unitOfMeasure,
        BigDecimal minStockAlert,
        UUID inventoryItemId,
        boolean linkedToInventory,
        Instant createdAt
    ) {
        this(
            id,
            tenantId,
            name,
            unitOfMeasure,
            minStockAlert,
            inventoryItemId,
            linkedToInventory,
            createdAt,
            null,
            null,
            null,
            null,
            null
        );
    }

    public IngredientDto(
        UUID id,
        UUID tenantId,
        String name,
        String unitOfMeasure,
        BigDecimal minStockAlert,
        Instant createdAt
    ) {
        this(id, tenantId, name, unitOfMeasure, minStockAlert, null, false, createdAt);
    }
}
