package com.restaurant.app.modules.analytics.api;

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
    List<StockBalanceDto> items
) {
    public StockReportDto {
        items = items != null ? List.copyOf(items) : List.of();
    }
}
