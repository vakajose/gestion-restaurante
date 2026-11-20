package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryItemDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String code,
    String name,
    String unit,
    InventoryItemType itemType,
    BigDecimal baseUnitCost,
    BigDecimal currentStock,
    BigDecimal minStock,
    boolean isActive,
    Instant createdAt,
    Instant updatedAt
) {
}
