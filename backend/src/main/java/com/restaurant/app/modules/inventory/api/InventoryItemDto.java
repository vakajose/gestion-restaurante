package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryItemDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID categoryId,
    String categoryName,
    String code,
    String barcode,
    String name,
    String unit,
    InventoryItemType itemType,
    InventoryItemNature itemNature,
    boolean trackLots,
    boolean trackExpiration,
    RotationPolicy rotationPolicy,
    Integer expiryAlertDays,
    BigDecimal baseUnitCost,
    BigDecimal currentStock,
    BigDecimal minStock,
    boolean isActive,
    Instant createdAt,
    Instant updatedAt
) {
    public InventoryItemDto(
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
        this(
            id,
            tenantId,
            branchId,
            null,
            null,
            code,
            null,
            name,
            unit,
            itemType,
            itemType == InventoryItemType.FINISHED_GOOD ? InventoryItemNature.MERCHANDISE : InventoryItemNature.RAW_MATERIAL,
            false,
            false,
            RotationPolicy.NONE,
            null,
            baseUnitCost,
            currentStock,
            minStock,
            isActive,
            createdAt,
            updatedAt
        );
    }
}
