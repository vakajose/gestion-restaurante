package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryCountSessionDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String sessionCode,
    UUID categoryId,
    String categoryName,
    InventoryCountStatus status,
    String notes,
    int totalItemsCounted,
    BigDecimal totalVarianceValue,
    UUID createdBy,
    UUID appliedBy,
    Instant createdAt,
    Instant appliedAt,
    List<InventoryCountLineDto> lines,
    UUID warehouseId
) {
    public InventoryCountSessionDto {
        lines = lines != null ? List.copyOf(lines) : List.of();
    }
}
