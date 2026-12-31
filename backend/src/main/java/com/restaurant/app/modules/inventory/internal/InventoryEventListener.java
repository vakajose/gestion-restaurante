package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.recovery.api.ProcessRecovery;
import com.restaurant.app.core.recovery.api.RecoverableListener;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Mueve el stock de cada venta. Si no puede, el proceso queda registrado y se reintenta. */
@Component
class InventoryEventListener {

    private final KardexService kardexService;
    private final ProcessRecovery processRecovery;
    private final RecoverableListener<OrderPaidEvent> saleDeduction;
    private final RecoverableListener<OrderCancelledEvent> saleCancellation;

    InventoryEventListener(
        KardexService kardexService,
        ProcessRecovery processRecovery,
        RecoverableListener<OrderPaidEvent> saleDeductionRecovery,
        RecoverableListener<OrderCancelledEvent> saleCancellationRecovery
    ) {
        this.kardexService = kardexService;
        this.processRecovery = processRecovery;
        this.saleDeduction = saleDeductionRecovery;
        this.saleCancellation = saleCancellationRecovery;
    }

    @ApplicationModuleListener(id = InventoryRecovery.SALE_DEDUCTION)
    void on(OrderPaidEvent event) {
        processRecovery.run(saleDeduction, event, () -> kardexService.processOrderDeduction(event));
    }

    @ApplicationModuleListener(id = InventoryRecovery.SALE_CANCELLATION)
    void on(OrderCancelledEvent event) {
        processRecovery.run(saleCancellation, event, () -> kardexService.processOrderCancellation(event));
    }
}
