package com.restaurant.app.support;

import com.restaurant.app.modules.inventory.internal.countercount.application.CounterCountService;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.awaitility.Awaitility.await;

/** Para las pruebas de caja sobre empresas que venden con inventario: cerrar exige contar el mostrador. */
public final class CounterCounting {

    private CounterCounting() {}

    /**
     * El descuento de una venta es asíncrono: si llega después de contar, deja un producto más en el
     * mostrador y el cierre pide contarlo. Hay que esperarlo antes de contar.
     */
    public static void awaitSaleDeductions(JdbcTemplate jdbc, UUID tenantId) {
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject(
            "SELECT COUNT(*) FROM event_publication WHERE completion_date IS NULL"
                + " AND listener_id = 'inventory.sale-deduction' AND serialized_event LIKE ?",
            Integer.class, "%" + tenantId + "%") == 0);
    }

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
