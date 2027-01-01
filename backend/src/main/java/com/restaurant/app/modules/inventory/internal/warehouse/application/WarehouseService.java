package com.restaurant.app.modules.inventory.internal.warehouse.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.StoredProduct;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferLine;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferOrder;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class WarehouseService {

    private final WarehouseStore store;
    private final StockPlaces stock;

    WarehouseService(WarehouseStore store, StockPlaces stock) {
        this.store = store;
        this.stock = stock;
    }

    public List<Warehouse> list(UUID tenantId, UUID branchId) {
        store.createDefaults(tenantId, branchId);
        return store.findByBranch(tenantId, branchId);
    }

    public Warehouse get(UUID tenantId, UUID warehouseId) {
        return store.findById(tenantId, warehouseId)
            .orElseThrow(() -> new EntityNotFoundException("Almacén", warehouseId));
    }

    public Warehouse create(UUID tenantId, UUID branchId, String name, WarehouseType type) {
        List<Warehouse> existing = list(tenantId, branchId);
        Warehouse warehouse = Warehouse.create(tenantId, branchId, name, type);
        requireFreeName(existing, warehouse);
        return store.save(warehouse);
    }

    public Warehouse update(UUID tenantId, UUID warehouseId, String name, boolean active) {
        Warehouse warehouse = get(tenantId, warehouseId);
        warehouse.rename(name);
        requireFreeName(store.findByBranch(tenantId, warehouse.branchId()), warehouse);
        if (active) {
            warehouse.activate();
        } else if (warehouse.active()) {
            boolean holdsStock = stock.productsIn(tenantId, warehouse.branchId(), warehouseId).stream()
                .anyMatch(product -> product.quantity().signum() != 0);
            warehouse.deactivate(holdsStock);
        }
        return store.save(warehouse);
    }

    @Transactional(readOnly = true)
    public List<StoredProduct> productsIn(UUID tenantId, UUID warehouseId) {
        Warehouse warehouse = get(tenantId, warehouseId);
        return stock.productsIn(tenantId, warehouse.branchId(), warehouseId);
    }

    public void transfer(
        UUID tenantId,
        UUID userId,
        UUID requestId,
        UUID sourceId,
        UUID destinationId,
        List<TransferLine> lines,
        String notes
    ) {
        TransferOrder order = new TransferOrder(
            requestId != null ? requestId : UUID.randomUUID(),
            get(tenantId, sourceId),
            get(tenantId, destinationId),
            lines
        );
        stock.reserve(order);
        if (!stock.alreadyMoved(tenantId, order.requestId())) {
            stock.move(order, notes, userId);
        }
    }

    private static void requireFreeName(List<Warehouse> existing, Warehouse candidate) {
        boolean taken = existing.stream().anyMatch(other ->
            !other.id().equals(candidate.id()) && other.name().equalsIgnoreCase(candidate.name()));
        if (taken) {
            throw new ResourceConflictException("Ya existe un almacén o mostrador llamado '" + candidate.name() + "'");
        }
    }
}
