package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Con qué stock empieza el mostrador (ADR-0045 §4.4); cada valor es su propia estrategia. */
public enum InitialStockMode {

    /** Se parte de lo contado en el último cierre. */
    LAST_CLOSE {
        @Override
        public List<CounterPlan> plan(StockSnapshot stock) {
            return List.of();
        }
    },

    /** Cada mostrador se completa hasta su configuración diaria; sin configuración no se mueve nada. */
    REPLENISH {
        @Override
        public List<CounterPlan> plan(StockSnapshot stock) {
            Map<UUID, Map<UUID, BigDecimal>> remaining = copy(stock.sources());
            List<CounterPlan> plans = new ArrayList<>();
            for (CounterStockLevels counter : stock.counters()) {
                List<PlanLine> lines = counter.targets().entrySet().stream()
                    .map(target -> {
                        UUID item = target.getKey();
                        BigDecimal onCounter = counter.onHand().getOrDefault(item, BigDecimal.ZERO);
                        BigDecimal needed = target.getValue().subtract(onCounter).max(BigDecimal.ZERO);
                        BigDecimal available = totalOf(item, remaining);
                        return new PlanLine(
                            item, onCounter, target.getValue(), available, take(item, needed, stock, remaining));
                    })
                    .toList();
                if (!lines.isEmpty()) {
                    plans.add(new CounterPlan(counter.counterId(), lines));
                }
            }
            return plans;
        }
    },

    /** Todo lo almacenado pasa al mostrador de ventas. */
    ALL_STOCK {
        @Override
        public List<CounterPlan> plan(StockSnapshot stock) {
            Map<UUID, Map<UUID, BigDecimal>> remaining = copy(stock.sources());
            Set<UUID> items = new LinkedHashSet<>();
            stock.sources().forEach(source -> items.addAll(source.available().keySet()));
            Map<UUID, BigDecimal> onHand = stock.counters().stream()
                .filter(counter -> counter.counterId().equals(stock.salesCounterId()))
                .findFirst()
                .map(CounterStockLevels::onHand)
                .orElse(Map.of());

            List<PlanLine> lines = new ArrayList<>();
            for (UUID item : items) {
                BigDecimal stored = totalOf(item, remaining);
                if (stored.signum() <= 0) {
                    continue;
                }
                BigDecimal onCounter = onHand.getOrDefault(item, BigDecimal.ZERO);
                lines.add(new PlanLine(
                    item, onCounter, onCounter.add(stored), stored, take(item, stored, stock, remaining)));
            }
            return lines.isEmpty() ? List.of() : List.of(new CounterPlan(stock.salesCounterId(), lines));
        }
    };

    public abstract List<CounterPlan> plan(StockSnapshot stock);

    private static Map<UUID, Map<UUID, BigDecimal>> copy(List<SourceStock> sources) {
        Map<UUID, Map<UUID, BigDecimal>> remaining = new HashMap<>();
        sources.forEach(source -> remaining.put(source.sourceId(), new HashMap<>(source.available())));
        return remaining;
    }

    private static BigDecimal totalOf(UUID item, Map<UUID, Map<UUID, BigDecimal>> remaining) {
        return remaining.values().stream()
            .map(source -> source.getOrDefault(item, BigDecimal.ZERO).max(BigDecimal.ZERO))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<Take> take(
        UUID item, BigDecimal needed, StockSnapshot stock, Map<UUID, Map<UUID, BigDecimal>> remaining
    ) {
        List<Take> takes = new ArrayList<>();
        BigDecimal pending = needed;
        for (SourceStock source : stock.sources()) {
            Map<UUID, BigDecimal> left = remaining.get(source.sourceId());
            BigDecimal quantity = left.getOrDefault(item, BigDecimal.ZERO).min(pending);
            if (quantity.signum() > 0) {
                takes.add(new Take(source.sourceId(), quantity));
                left.merge(item, quantity.negate(), BigDecimal::add);
                pending = pending.subtract(quantity);
            }
        }
        return takes;
    }
}
