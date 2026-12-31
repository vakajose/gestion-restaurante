package com.restaurant.app.modules.inventory.internal.orderstock.infrastructure;

import com.restaurant.app.modules.inventory.internal.orderstock.application.OrderStockStore;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderStockApplication;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class OrderStockJpaStore implements OrderStockStore {

    private final OrderStockApplicationRepository repository;

    OrderStockJpaStore(OrderStockApplicationRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<OrderStockApplication> find(UUID tenantId, UUID orderId, StockOperation operation) {
        return repository.findByTenantIdAndOrderIdAndOperation(tenantId, orderId, operation)
            .map(OrderStockApplicationEntity::toDomain);
    }

    @Override
    public void add(OrderStockApplication application) {
        repository.saveAndFlush(new OrderStockApplicationEntity(application));
    }

    @Override
    public boolean existsAppliedLate(UUID tenantId, UUID branchId, Set<UUID> itemIds, Instant moment) {
        return !itemIds.isEmpty() && repository.existsAppliedLate(tenantId, branchId, itemIds, moment);
    }
}
