package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.recovery.api.ProcessSubject;
import com.restaurant.app.core.recovery.api.RecoverableListener;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.stream.Collectors;

/** Procesos de Inventario que se reintentan. Los identificadores se guardan con cada evento: no cambiarlos. */
@Configuration(proxyBeanMethods = false)
class InventoryRecovery {

    static final String SALE_DEDUCTION = "inventory.sale-deduction";
    static final String SALE_CANCELLATION = "inventory.sale-cancellation";

    @Bean
    RecoverableListener<OrderPaidEvent> saleDeductionRecovery() {
        return new RecoverableListener<>(SALE_DEDUCTION, OrderPaidEvent.class, event -> new ProcessSubject(
            event.tenantId(), event.branchId(), event.orderId(), event.ticketNumber(), describe(event), event.paidAt()));
    }

    @Bean
    RecoverableListener<OrderCancelledEvent> saleCancellationRecovery() {
        return new RecoverableListener<>(SALE_CANCELLATION, OrderCancelledEvent.class, event -> new ProcessSubject(
            event.tenantId(), event.branchId(), event.orderId(), event.ticketNumber(), null, event.cancelledAt()));
    }

    private static String describe(OrderPaidEvent event) {
        return event.items().stream().map(InventoryRecovery::describe).collect(Collectors.joining(", "));
    }

    private static String describe(OrderItemSummary item) {
        return item.quantity() + " × " + item.dishName();
    }
}
