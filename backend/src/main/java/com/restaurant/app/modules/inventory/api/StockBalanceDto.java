package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StockBalanceDto(
    UUID id,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String unit,
    UUID categoryId,
    String categoryName,
    InventoryItemNature itemNature,
    BigDecimal currentQuantity,
    BigDecimal averageUnitCost,
    BigDecimal totalValue,
    BigDecimal minStock,
    boolean isLowStock,
    BigDecimal availableNonExpiredQuantity,
    BigDecimal expiredQuantity,
    BigDecimal expiringSoonQuantity,
    int activeLotsCount,
    Instant lastUpdated
) {
}
