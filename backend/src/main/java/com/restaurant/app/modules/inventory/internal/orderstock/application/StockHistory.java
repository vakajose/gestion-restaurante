package com.restaurant.app.modules.inventory.internal.orderstock.application;

import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderRef;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lo que el Kardex y los conteos físicos saben de cada producto. */
public interface StockHistory {

    /** Último conteo aplicado o ajuste manual de cada producto, posterior a {@code since}. */
    Map<UUID, Instant> lastCountsAfter(UUID tenantId, UUID branchId, Set<UUID> itemIds, Instant since);

    /** Salidas registradas para la venta. Solo hace falta para ventas anteriores a la constancia. */
    Map<UUID, BigDecimal> exitsOf(OrderRef order);
}
