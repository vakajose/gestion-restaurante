package com.restaurant.app.modules.inventory.internal.orderstock.application;

import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderRef;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderStockApplication;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Decide qué debe mover una venta o su anulación y deja la constancia en la misma transacción que el movimiento.
 * Quien llama ya reservó el stock de los productos, para que dos intentos simultáneos no decidan a la vez.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class OrderStockService {

    private final OrderStockStore store;
    private final StockHistory history;

    OrderStockService(OrderStockStore store, StockHistory history) {
        this.store = store;
        this.history = history;
    }

    /** Vacío si la venta ya se procesó. */
    public Optional<OrderStockApplication> registerDeduction(
        OrderRef order, Instant soldAt, Map<UUID, BigDecimal> quantities
    ) {
        if (quantities.isEmpty() || isRegistered(order, StockOperation.DEDUCTION)) {
            return Optional.empty();
        }
        return Optional.of(apply(order, StockOperation.DEDUCTION, soldAt, quantities));
    }

    /** Cantidades que deben volver al stock. No vuelve lo que se contó después de anular: el conteo ya lo incluye. */
    public Map<UUID, BigDecimal> registerReturn(
        OrderRef order, Instant cancelledAt, Map<UUID, BigDecimal> soldQuantities
    ) {
        if (isRegistered(order, StockOperation.CANCELLATION)) {
            return Map.of();
        }
        Map<UUID, BigDecimal> returnable = store.find(order.tenantId(), order.orderId(), StockOperation.DEDUCTION)
            .map(OrderStockApplication::returnableQuantities)
            .orElseGet(() -> history.exitsOf(order));
        if (!returnable.isEmpty()) {
            return apply(order, StockOperation.CANCELLATION, cancelledAt, returnable).appliedQuantities();
        }
        Instant now = Instant.now();
        for (StockOperation operation : StockOperation.values()) {
            if (!isRegistered(order, operation)) {
                store.add(OrderStockApplication.cancelledBeforeApply(order, operation, cancelledAt, now, soldQuantities));
            }
        }
        return Map.of();
    }

    /** Anulación que no devuelve stock (merma o plato en vitrina). Falso si ya se procesó. */
    public boolean registerCancellationWithoutReturn(OrderRef order, Instant cancelledAt) {
        if (isRegistered(order, StockOperation.CANCELLATION)) {
            return false;
        }
        store.add(new OrderStockApplication(
            order, StockOperation.CANCELLATION, cancelledAt, Instant.now(), List.of()));
        return true;
    }

    /** Aplicar un conteo iniciado antes de un movimiento atrasado lo restaría o sumaría dos veces. */
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public void requireCountUpToDate(UUID tenantId, UUID branchId, Set<UUID> itemIds, Instant countedAt) {
        if (store.existsAppliedLate(tenantId, branchId, itemIds, countedAt)) {
            throw new ResourceConflictException(
                "Mientras contaba se registró una venta anterior al conteo. Antes de aplicarlo, recalcule las diferencias "
                + "con las mismas cantidades contadas.");
        }
    }

    private OrderStockApplication apply(
        OrderRef order, StockOperation operation, Instant occurredAt, Map<UUID, BigDecimal> quantities
    ) {
        Map<UUID, Instant> lastCounts = history.lastCountsAfter(
            order.tenantId(), order.branchId(), quantities.keySet(), occurredAt);
        OrderStockApplication application = OrderStockApplication.apply(
            order, operation, occurredAt, Instant.now(), quantities, lastCounts);
        store.add(application);
        return application;
    }

    private boolean isRegistered(OrderRef order, StockOperation operation) {
        return store.find(order.tenantId(), order.orderId(), operation).isPresent();
    }
}
