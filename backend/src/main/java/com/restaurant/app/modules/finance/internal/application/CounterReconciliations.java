package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.CounterReconciliationPort;
import com.restaurant.app.modules.finance.api.CounterSummaryDto;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** El cuadre de mostrador visto desde Caja. Sin adaptador, los turnos solo cuadran la caja. */
@Component
class CounterReconciliations {

    private final ObjectProvider<CounterReconciliationPort> port;

    CounterReconciliations(ObjectProvider<CounterReconciliationPort> port) {
        this.port = port;
    }

    boolean shiftOpened(CashShift shift) {
        CounterReconciliationPort counter = port.getIfAvailable();
        return counter != null && counter.shiftOpened(shift.tenantId(), shift.branchId(), shift.id(), shift.counterId());
    }

    void confirmCount(CashShift shift) {
        port.ifAvailable(counter -> counter.confirmCount(shift.tenantId(), shift.id()));
    }

    void discardCount(CashShift shift) {
        port.ifAvailable(counter -> counter.discardCount(shift.tenantId(), shift.id()));
    }

    void returnCount(CashShift shift) {
        port.ifAvailable(counter -> counter.returnCount(shift.tenantId(), shift.id()));
    }

    void settle(CashShift shift, UUID userId) {
        port.ifAvailable(counter -> counter.settle(shift.tenantId(), shift.id(), userId));
    }

    Map<UUID, CounterSummaryDto> summaries(UUID tenantId, Collection<UUID> shiftIds) {
        CounterReconciliationPort counter = port.getIfAvailable();
        return counter == null || shiftIds.isEmpty() ? Map.of() : counter.summaries(tenantId, shiftIds);
    }

    Optional<CounterSummaryDto> summaryOf(CashShift shift) {
        return shift.counterReconciliation() == null
            ? Optional.empty()
            : Optional.ofNullable(summaries(shift.tenantId(), java.util.List.of(shift.id())).get(shift.id()));
    }

    boolean differs(CashShift shift) {
        return summaryOf(shift).map(summary -> summary.productsWithDifference() > 0).orElse(false);
    }
}
