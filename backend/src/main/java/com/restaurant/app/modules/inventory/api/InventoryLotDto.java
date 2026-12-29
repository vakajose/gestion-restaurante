package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InventoryLotDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String unit,
    String lotCode,
    LocalDate receivedDate,
    LocalDate expirationDate,
    Long daysToExpiration,
    String expirySemaphore,
    BigDecimal unitCost,
    BigDecimal initialQuantity,
    BigDecimal currentQuantity,
    InventoryLotStatus status,
    UUID batchLoadId,
    Instant createdAt
) {
}
