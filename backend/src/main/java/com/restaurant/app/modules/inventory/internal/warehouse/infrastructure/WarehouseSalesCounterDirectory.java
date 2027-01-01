package com.restaurant.app.modules.inventory.internal.warehouse.infrastructure;

import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.modules.finance.api.SalesCounterDirectory;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseService;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
class WarehouseSalesCounterDirectory implements SalesCounterDirectory {

    private final WarehouseService warehouses;
    private final SalesCounters salesCounters;
    private final ObjectProvider<ConsumptionResolverPort> catalog;

    WarehouseSalesCounterDirectory(
        WarehouseService warehouses,
        SalesCounters salesCounters,
        ObjectProvider<ConsumptionResolverPort> catalog
    ) {
        this.warehouses = warehouses;
        this.salesCounters = salesCounters;
        this.catalog = catalog;
    }

    @Override
    public List<Counter> activeCounters(UUID tenantId, UUID branchId) {
        ConsumptionResolverPort resolver = catalog.getIfAvailable();
        if (resolver == null || !resolver.hasLinkedProducts(tenantId)) {
            return List.of();
        }
        UUID main = salesCounters.mainCounterOf(tenantId, branchId);
        return warehouses.list(tenantId, branchId).stream()
            .filter(place -> place.active() && place.type() == WarehouseType.COUNTER)
            .sorted(Comparator.comparing((Warehouse place) -> !place.id().equals(main))
                .thenComparing(Warehouse::name, String.CASE_INSENSITIVE_ORDER))
            .map(place -> new Counter(place.id(), place.name()))
            .toList();
    }
}
