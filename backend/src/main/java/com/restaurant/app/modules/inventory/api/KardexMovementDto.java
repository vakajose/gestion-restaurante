package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record KardexMovementDto(
    UUID id,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String unit,
    String movementType,
    String movementReason,
    BigDecimal quantity,
    BigDecimal unitCost,
    BigDecimal totalCost,
    BigDecimal balanceQuantity,
    UUID lotId,
    String lotCode,
    String notes,
    UUID referenceId,
    Instant movementDate,
    UUID createdBy,
    String warehouseName
) {
}
