package com.restaurant.app.modules.inventory.internal.countercount.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.modules.finance.api.CounterReconciliationPort;
import com.restaurant.app.modules.finance.api.CounterSummaryDto;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCount;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterLine;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Conteo del mostrador de cada turno e implementación del puerto que usa Caja. */
@Service
@Transactional
public class CounterCountService implements CounterReconciliationPort {

    private final CounterCountStore store;
    private final CounterStock stock;
    private final SalesCounters salesCounters;
    private final ObjectProvider<ConsumptionResolverPort> catalog;

    CounterCountService(
        CounterCountStore store,
        CounterStock stock,
        SalesCounters salesCounters,
        ObjectProvider<ConsumptionResolverPort> catalog
    ) {
        this.store = store;
        this.stock = stock;
        this.salesCounters = salesCounters;
        this.catalog = catalog;
    }

    /** Aplica solo a quien vende productos del catálogo vinculados al inventario. */
    @Override
    public boolean shiftOpened(UUID tenantId, UUID branchId, UUID shiftId, UUID counterId) {
        ConsumptionResolverPort resolver = catalog.getIfAvailable();
        if (resolver == null || !resolver.hasLinkedProducts(tenantId)) {
            return false;
        }
        if (store.findByShift(tenantId, shiftId).isPresent()) {
            return true;
        }
        UUID counter = counterId != null ? counterId : salesCounters.mainCounterOf(tenantId, branchId);
        Map<UUID, BigDecimal> onHand = stock.quantities(tenantId, branchId, counter);
        Map<UUID, BigDecimal> pending = pendingOn(tenantId, branchId, counter);
        Map<UUID, BigDecimal> products = new LinkedHashMap<>();
        onHand.forEach((itemId, quantity) -> {
            if (quantity.signum() != 0) {
                products.put(itemId, quantity);
            }
        });
        pending.keySet().forEach(itemId -> products.put(itemId, onHand.getOrDefault(itemId, BigDecimal.ZERO)));
        store.save(CounterCount.open(tenantId, branchId, counter, shiftId, Instant.now(), products, pending));
        return true;
    }

    /** Lo que el último conteo encontró distinto y todavía no se ajustó. */
    private Map<UUID, BigDecimal> pendingOn(UUID tenantId, UUID branchId, UUID counter) {
        return store.latestConfirmed(tenantId, counter)
            .map(previous -> {
                Map<UUID, BigDecimal> pending = new LinkedHashMap<>(previous.pendingCorrections());
                if (!pending.isEmpty()) {
                    stock.countedByHandSince(tenantId, branchId, Set.copyOf(pending.keySet()), previous.confirmedAt())
                        .forEach(pending::remove);
                }
                return pending;
            })
            .orElseGet(LinkedHashMap::new);
    }

    /** El conteo con los productos que llegaron al mostrador después de abrir. */
    @Transactional(readOnly = true)
    public CounterCount current(UUID tenantId, UUID shiftId) {
        CounterCount count = require(tenantId, shiftId);
        includeArrivals(count, onHand(count));
        return count;
    }

    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> onHand(CounterCount count) {
        return stock.quantities(count.tenantId(), count.branchId(), count.warehouseId());
    }

    @Transactional(readOnly = true)
    public Map<UUID, CounterStock.Product> products(CounterCount count) {
        return stock.products(count.tenantId(), count.lines().stream().map(CounterLine::itemId).toList());
    }

    public void verify(UUID tenantId, UUID shiftId, Map<UUID, BigDecimal> counted, UUID userId) {
        CounterCount count = require(tenantId, shiftId);
        Map<UUID, BigDecimal> onHand = onHand(count);
        includeArrivals(count, onHand);
        count.verify(counted, onHand, userId, Instant.now());
        store.save(count);
    }

    public void saveCount(
        UUID tenantId, UUID shiftId, Map<UUID, BigDecimal> counted, Map<UUID, String> zeroReasons
    ) {
        CounterCount count = require(tenantId, shiftId);
        includeArrivals(count, onHand(count));
        count.saveCount(counted, zeroReasons);
        store.save(count);
    }

    @Override
    public void confirmCount(UUID tenantId, UUID shiftId) {
        change(tenantId, shiftId, count -> {
            Map<UUID, BigDecimal> onHand = onHand(count);
            includeArrivals(count, onHand);
            count.confirm(onHand, Instant.now());
        });
    }

    @Override
    public void discardCount(UUID tenantId, UUID shiftId) {
        change(tenantId, shiftId, CounterCount::discardClosingCount);
    }

    @Override
    public void returnCount(UUID tenantId, UUID shiftId) {
        change(tenantId, shiftId, CounterCount::returnForCorrection);
    }

    /** Suma al inventario la diferencia, sin pisar lo vendido después ni lo que otro conteo ya corrigió. */
    @Override
    public void settle(UUID tenantId, UUID shiftId, UUID userId) {
        change(tenantId, shiftId, count -> {
            Set<UUID> items = count.lines().stream().map(CounterLine::itemId).collect(Collectors.toSet());
            if (items.isEmpty()) {
                return;
            }
            Set<UUID> covered = new HashSet<>(
                stock.countedByHandSince(tenantId, count.branchId(), items, count.confirmedAt()));
            covered.addAll(store.settledAfter(tenantId, count.warehouseId(), count.confirmedAt()));
            covered.forEach(count::cover);

            Map<UUID, BigDecimal> differences = count.settle();
            if (differences.isEmpty()) {
                return;
            }
            stock.adjust(tenantId, count.branchId(), count.warehouseId(), shiftId, differences, userId);
            store.followingOf(tenantId, count.warehouseId(), count.confirmedAt()).stream()
                .filter(other -> !other.shiftId().equals(shiftId))
                .forEach(other -> {
                    differences.forEach(other::absorbAdjustment);
                    store.save(other);
                });
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, CounterSummaryDto> summaries(UUID tenantId, Collection<UUID> shiftIds) {
        return store.findByShifts(tenantId, shiftIds).stream()
            .collect(Collectors.toMap(
                CounterCount::shiftId,
                count -> new CounterSummaryDto(count.verifiedAt() != null, count.productsWithDifference())));
    }

    /** Ventas de un turno que se descontaron cuando su mostrador ya estaba contado. */
    public void recordLateSale(UUID tenantId, UUID shiftId, Map<UUID, BigDecimal> sold) {
        store.findByShift(tenantId, shiftId)
            .filter(count -> count.confirmedAt() != null)
            .ifPresent(count -> {
                sold.forEach(count::recordLateSale);
                store.save(count);
            });
    }

    private static void includeArrivals(CounterCount count, Map<UUID, BigDecimal> onHand) {
        onHand.forEach((itemId, quantity) -> {
            if (quantity.signum() != 0) {
                count.include(itemId);
            }
        });
    }

    private void change(UUID tenantId, UUID shiftId, Consumer<CounterCount> change) {
        store.findByShift(tenantId, shiftId).ifPresent(count -> {
            change.accept(count);
            store.save(count);
        });
    }

    private CounterCount require(UUID tenantId, UUID shiftId) {
        return store.findByShift(tenantId, shiftId)
            .orElseThrow(() -> new EntityNotFoundException("Este turno no cuadra mostrador"));
    }
}
