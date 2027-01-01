package com.restaurant.app.modules.inventory.internal.warehouse.infrastructure;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseStore;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class WarehouseJpaStore implements WarehouseStore {

    private final WarehouseRepository repository;
    private final TransactionTemplate newTransaction;
    private final TransactionTemplate currentTransaction;

    WarehouseJpaStore(WarehouseRepository repository, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.currentTransaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public List<Warehouse> findByBranch(UUID tenantId, UUID branchId) {
        return repository.findByTenantIdAndBranchId(tenantId, branchId).stream()
            .map(WarehouseEntity::toDomain)
            .sorted(Comparator.comparing((Warehouse w) -> !w.defaultSalesPoint())
                .thenComparing(Warehouse::type)
                .thenComparing(Warehouse::name, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    @Override
    public Optional<Warehouse> findById(UUID tenantId, UUID warehouseId) {
        return repository.findByTenantIdAndId(tenantId, warehouseId).map(WarehouseEntity::toDomain);
    }

    @Override
    public Optional<UUID> findSalesPointId(UUID tenantId, UUID branchId) {
        return repository.findByTenantIdAndBranchIdAndDefaultSalesPointTrue(tenantId, branchId)
            .map(entity -> entity.toDomain().id());
    }

    @Override
    public Warehouse save(Warehouse warehouse) {
        WarehouseEntity entity = warehouse.id() == null
            ? new WarehouseEntity(warehouse.tenantId(), warehouse.branchId(), warehouse.name(), warehouse.type(), false)
            : repository.findByTenantIdAndId(warehouse.tenantId(), warehouse.id())
                .orElseThrow(() -> new EntityNotFoundException("Almacén", warehouse.id()));
        entity.apply(warehouse);
        return repository.saveAndFlush(entity).toDomain();
    }

    @Override
    public void createDefaults(UUID tenantId, UUID branchId) {
        if (repository.existsByTenantIdAndBranchId(tenantId, branchId)) {
            return;
        }
        // Una consulta de solo lectura no puede escribir; en otro caso se usa la transacción en curso,
        // que puede ser la misma que está creando la sucursal.
        TransactionTemplate template = TransactionSynchronizationManager.isCurrentTransactionReadOnly()
            ? newTransaction
            : currentTransaction;
        template.executeWithoutResult(status -> {
            repository.insertIfAbsent(
                UUID.randomUUID(), tenantId, branchId, "Mostrador", WarehouseType.COUNTER.name(), true);
            repository.insertIfAbsent(
                UUID.randomUUID(), tenantId, branchId, "Almacén", WarehouseType.STORAGE.name(), false);
        });
    }
}
