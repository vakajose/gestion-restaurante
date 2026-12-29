package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryMovementReportRowDto(
    UUID movementId,
    UUID branchId,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String categoryName,
    InventoryItemNature itemNature,
    String unit,
    UUID lotId,
    String lotCode,
    String movementType,
    String movementReason,
    BigDecimal quantity,
    BigDecimal unitCost,
    BigDecimal totalCost,
    BigDecimal balanceQuantity,
    UUID referenceId,
    String notes,
    Instant movementDate,
    UUID createdBy
) {
}
