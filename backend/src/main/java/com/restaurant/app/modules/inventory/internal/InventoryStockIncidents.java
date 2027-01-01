package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.recovery.api.FailedProcessQueryApi;
import com.restaurant.app.modules.finance.api.ShiftStockIncidents;
import com.restaurant.app.modules.finance.api.StockIncidentDto;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class InventoryStockIncidents implements ShiftStockIncidents {

    private final FailedProcessQueryApi failedProcesses;

    InventoryStockIncidents(FailedProcessQueryApi failedProcesses) {
        this.failedProcesses = failedProcesses;
    }

    @Override
    public List<StockIncidentDto> ofOrders(UUID tenantId, Collection<UUID> orderIds) {
        return failedProcesses.unresolvedOf(tenantId, Set.of(InventoryRecovery.SALE_DEDUCTION), orderIds).stream()
            .map(process -> new StockIncidentDto(
                process.referenceId(), process.label(), process.detail(), process.status().name(),
                process.occurredAt()))
            .toList();
    }
}
