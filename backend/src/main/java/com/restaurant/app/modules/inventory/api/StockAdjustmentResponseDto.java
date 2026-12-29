package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record StockAdjustmentResponseDto(
    UUID branchId,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String unit,
    MovementReason reason,
    String movementType,
    BigDecimal quantityAdjusted,
    BigDecimal newBranchStock,
    BigDecimal averageUnitCost,
    List<UUID> kardexMovementIds,
    List<UUID> affectedLotIds,
    List<String> warnings
) {
    public StockAdjustmentResponseDto {
        kardexMovementIds = kardexMovementIds != null ? List.copyOf(kardexMovementIds) : List.of();
        affectedLotIds = affectedLotIds != null ? List.copyOf(affectedLotIds) : List.of();
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
    }
}
