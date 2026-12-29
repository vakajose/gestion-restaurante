package com.restaurant.app.modules.analytics.api;

import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record StockReportDto(
    UUID branchId,
    long totalItems,
    long healthyCount,
    long lowStockCount,
    long outOfStockCount,
    BigDecimal totalInventoryValue,
    List<StockBalanceDto> items,
    boolean consolidated,
    List<NatureValuationSummary> byNature,
    List<CategoryValuationSummary> byCategory
) {
    public StockReportDto(
        UUID branchId,
        long totalItems,
        long healthyCount,
        long lowStockCount,
        long outOfStockCount,
        BigDecimal totalInventoryValue,
        List<StockBalanceDto> items
    ) {
        this(branchId, totalItems, healthyCount, lowStockCount, outOfStockCount, totalInventoryValue, items, false, List.of(), List.of());
    }

    public StockReportDto {
        items = items != null ? List.copyOf(items) : List.of();
        byNature = byNature != null ? List.copyOf(byNature) : List.of();
        byCategory = byCategory != null ? List.copyOf(byCategory) : List.of();
    }

    public record NatureValuationSummary(
        InventoryItemNature itemNature,
        long itemsCount,
        BigDecimal totalValue
    ) {
    }

    public record CategoryValuationSummary(
        UUID categoryId,
        String categoryName,
        long itemsCount,
        BigDecimal totalValue
    ) {
    }
}
