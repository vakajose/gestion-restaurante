package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InventoryBatchLoadItemDto(
    UUID id,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    BigDecimal quantity,
    BigDecimal totalCost,
    BigDecimal unitCost,
    UUID kardexMovementId,
    UUID packagingId,
    String packagingName,
    BigDecimal packagingFactor,
    BigDecimal enteredQuantity,
    UUID lotId,
    String lotCode,
    LocalDate expirationDate
) {
    public InventoryBatchLoadItemDto(
        UUID id,
        UUID inventoryItemId,
        String itemCode,
        String itemName,
        BigDecimal quantity,
        BigDecimal totalCost,
        BigDecimal unitCost,
        UUID kardexMovementId
    ) {
        this(
            id, inventoryItemId, itemCode, itemName, quantity, totalCost, unitCost, kardexMovementId,
            null, null, BigDecimal.ONE, quantity, null, null, null
        );
    }
}
