package com.restaurant.app.modules.inventory.internal.countercount.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Puerto de salida: el stock del mostrador. */
public interface CounterStock {

    record Product(String code, String name, String unit) {}

    Map<UUID, BigDecimal> quantities(UUID tenantId, UUID branchId, UUID warehouseId);

    Map<UUID, Product> products(UUID tenantId, Collection<UUID> itemIds);

    /** Productos con un conteo o ajuste manual aplicado después del momento indicado. */
    Set<UUID> countedByHandSince(UUID tenantId, UUID branchId, Set<UUID> itemIds, Instant since);

    /** Suma cada diferencia al mostrador; el turno queda como referencia en el Kardex. */
    void adjust(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        UUID shiftId,
        Map<UUID, BigDecimal> differences,
        UUID userId
    );
}
