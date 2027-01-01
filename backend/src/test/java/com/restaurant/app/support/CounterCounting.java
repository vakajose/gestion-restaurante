package com.restaurant.app.support;

import com.restaurant.app.modules.inventory.internal.countercount.application.CounterCountService;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Para las pruebas de caja sobre empresas que venden con inventario: cerrar exige contar el mostrador. */
public final class CounterCounting {

    private CounterCounting() {}

    /** Anota en el mostrador del turno lo mismo que hay registrado. Sin mostrador no hace nada. */
    public static void countAsRegistered(CounterCountService counts, UUID tenantId, UUID shiftId) {
        if (counts.summaries(tenantId, List.of(shiftId)).isEmpty()) {
            return;
        }
        var count = counts.current(tenantId, shiftId);
        var onHand = counts.onHand(count);
        Map<UUID, BigDecimal> counted = new LinkedHashMap<>();
        Map<UUID, String> zeroReasons = new LinkedHashMap<>();
        count.lines().forEach(line -> {
            counted.put(line.itemId(), onHand.getOrDefault(line.itemId(), BigDecimal.ZERO).max(BigDecimal.ZERO));
            zeroReasons.put(line.itemId(), "Sin existencias");
        });
        counts.saveCount(tenantId, shiftId, counted, zeroReasons);
    }
}
