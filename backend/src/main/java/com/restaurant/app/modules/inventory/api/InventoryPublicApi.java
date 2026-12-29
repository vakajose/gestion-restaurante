package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryPublicApi {

    Optional<BigDecimal> getAvailableStock(UUID tenantId, UUID branchId, UUID inventoryItemId);

    Optional<BigDecimal> getEffectiveSellableStock(UUID tenantId, UUID branchId, UUID inventoryItemId);

    List<StockBalanceDto> getBranchStockSummary(UUID tenantId, UUID branchId);

    List<StockBalanceDto> getStockSummary(
        UUID tenantId,
        UUID branchId,
        UUID categoryId,
        InventoryItemNature itemNature,
        boolean lowStockOnly,
        boolean consolidated
    );

    void registerInitialStock(UUID tenantId, UUID branchId, InitialStockRequest request);

    StockBalanceDto adjustStock(UUID tenantId, UUID branchId, StockAdjustmentRequest request, UUID userId);

    List<KardexMovementDto> getKardexMovements(UUID tenantId, UUID branchId, UUID inventoryItemId);

    InventoryLotReportDto getInventoryLotsReport(
        UUID tenantId,
        UUID branchId,
        UUID categoryId,
        InventoryItemNature itemNature,
        InventoryLotStatus status,
        Integer expiringWithinDays,
        boolean expiredOnly
    );

    InventoryMovementReportDto getInventoryMovementsReport(
        UUID tenantId,
        UUID branchId,
        Instant fromInclusive,
        Instant toExclusive,
        UUID categoryId,
        InventoryItemNature itemNature,
        String movementType,
        MovementReason movementReason
    );

    long countItemsByTenant(UUID tenantId);

    TenantInventoryMetricsDto getTenantInventoryMetrics(UUID tenantId);
}
