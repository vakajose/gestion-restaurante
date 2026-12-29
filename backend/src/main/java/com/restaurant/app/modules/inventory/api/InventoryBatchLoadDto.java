package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryBatchLoadDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String documentType,
    String documentNumber,
    String supplierName,
    String notes,
    BigDecimal totalAmount,
    int itemCount,
    UUID loadedBy,
    Instant createdAt,
    List<InventoryBatchLoadItemDto> items,
    UUID clientBatchId
) {
    public InventoryBatchLoadDto {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public InventoryBatchLoadDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String documentType,
        String documentNumber,
        String supplierName,
        String notes,
        BigDecimal totalAmount,
        int itemCount,
        UUID loadedBy,
        Instant createdAt,
        List<InventoryBatchLoadItemDto> items
    ) {
        this(id, tenantId, branchId, documentType, documentNumber, supplierName, notes, totalAmount, itemCount, loadedBy, createdAt, items, null);
    }
}
