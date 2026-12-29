package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InventoryLotReportRowDto(
    UUID lotId,
    UUID branchId,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String categoryName,
    InventoryItemNature itemNature,
    String unit,
    String lotCode,
    LocalDate receivedDate,
    LocalDate expirationDate,
    Long daysToExpiration,
    String expirySemaphore,
    BigDecimal currentQuantity,
    BigDecimal lotUnitCost,
    BigDecimal wacUnitCost,
    BigDecimal lotTotalValue,
    BigDecimal wacTotalValue,
    InventoryLotStatus status
) {
}
