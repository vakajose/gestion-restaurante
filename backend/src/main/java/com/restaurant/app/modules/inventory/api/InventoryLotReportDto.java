package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record InventoryLotReportDto(
    UUID branchId,
    int totalActiveLots,
    int expiredLotsCount,
    BigDecimal expiredValue,
    int expiringSoonCount,
    BigDecimal expiringSoonValue,
    BigDecimal totalLotValuation,
    BigDecimal totalWacValuation,
    List<InventoryLotReportRowDto> lots
) {
    public InventoryLotReportDto {
        lots = lots != null ? List.copyOf(lots) : List.of();
    }
}
