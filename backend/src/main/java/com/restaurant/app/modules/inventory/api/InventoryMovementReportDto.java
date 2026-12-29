package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryMovementReportDto(
    UUID branchId,
    Instant fromInclusive,
    Instant toExclusive,
    BigDecimal purchasesTotalValue,
    BigDecimal posSalesTotalValue,
    BigDecimal operationalConsumptionTotalValue,
    BigDecimal wasteAndExpiredTotalValue,
    BigDecimal countAdjustmentNetValue,
    BigDecimal otherTotalValue,
    List<InventoryMovementReportRowDto> movements
) {
    public InventoryMovementReportDto {
        movements = movements != null ? List.copyOf(movements) : List.of();
    }
}
