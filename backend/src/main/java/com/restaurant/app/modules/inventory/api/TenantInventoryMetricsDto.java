package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;

/**
 * Métricas agregadas del tamaño y valorización del inventario de un inquilino.
 */
public record TenantInventoryMetricsDto(
    long stockRecordsCount,
    long distinctItemsCount,
    BigDecimal totalUnitsOnHand,
    BigDecimal totalValuation
) {
}
