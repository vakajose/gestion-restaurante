package com.restaurant.app.modules.inventory.internal.orderstock.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Constancia de que una venta, o su anulación, ya se procesó en el stock. Existe a lo sumo una por operación. */
public record OrderStockApplication(
    OrderRef order,
    StockOperation operation,
    Instant occurredAt,
    Instant appliedAt,
    List<StockLine> lines
) {
    private static final Duration ON_TIME = Duration.ofMinutes(2);

    public OrderStockApplication {
        lines = List.copyOf(lines);
    }

    /** Un producto contado después de la operación ya tiene su stock corregido: no se vuelve a mover. */
    public static OrderStockApplication apply(
        OrderRef order,
        StockOperation operation,
        Instant occurredAt,
        Instant now,
        Map<UUID, BigDecimal> quantities,
        Map<UUID, Instant> lastCounts
    ) {
        List<StockLine> lines = quantities.entrySet().stream()
            .map(entry -> line(entry.getKey(), entry.getValue(), occurredAt, lastCounts.get(entry.getKey())))
            .toList();
        return new OrderStockApplication(order, operation, occurredAt, now, lines);
    }

    /** La venta se anuló y el producto volvió antes de descontarse: ninguna de las dos mueve stock. */
    public static OrderStockApplication cancelledBeforeApply(
        OrderRef order,
        StockOperation operation,
        Instant occurredAt,
        Instant now,
        Map<UUID, BigDecimal> quantities
    ) {
        List<StockLine> lines = quantities.entrySet().stream()
            .map(entry -> new StockLine(entry.getKey(), entry.getValue(), ItemOutcome.CANCELLED_BEFORE_APPLY, null))
            .toList();
        return new OrderStockApplication(order, operation, occurredAt, now, lines);
    }

    public Map<UUID, BigDecimal> appliedQuantities() {
        return quantitiesWith(EnumSet.of(ItemOutcome.APPLIED));
    }

    /** Lo que salió del estante: lo descontado y lo que un conteo ya había restado. */
    public Map<UUID, BigDecimal> returnableQuantities() {
        return quantitiesWith(EnumSet.of(ItemOutcome.APPLIED, ItemOutcome.COVERED_BY_COUNT));
    }

    private Map<UUID, BigDecimal> quantitiesWith(Set<ItemOutcome> outcomes) {
        Map<UUID, BigDecimal> quantities = new LinkedHashMap<>();
        for (StockLine line : lines) {
            if (outcomes.contains(line.outcome())) {
                quantities.put(line.itemId(), line.quantity());
            }
        }
        return quantities;
    }

    public Set<UUID> appliedItems() {
        return lines.stream()
            .filter(line -> line.outcome() == ItemOutcome.APPLIED)
            .map(StockLine::itemId)
            .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isLate() {
        return Duration.between(occurredAt, appliedAt).compareTo(ON_TIME) >= 0;
    }

    private static StockLine line(UUID itemId, BigDecimal quantity, Instant occurredAt, Instant countedAt) {
        return countedAt != null && countedAt.isAfter(occurredAt)
            ? new StockLine(itemId, quantity, ItemOutcome.COVERED_BY_COUNT, countedAt)
            : new StockLine(itemId, quantity, ItemOutcome.APPLIED, null);
    }
}
