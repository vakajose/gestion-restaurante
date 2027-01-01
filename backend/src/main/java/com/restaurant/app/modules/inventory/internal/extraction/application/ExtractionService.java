package com.restaurant.app.modules.inventory.internal.extraction.application;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.modules.inventory.internal.extraction.domain.ExtractionOrder;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import com.restaurant.app.modules.inventory.internal.warehouse.application.StockPlaces;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseService;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.StoredProduct;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferLine;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Extracción de un almacén al mostrador, que se mueve solo cuando un supervisor la aprueba. */
@Service
@Transactional
public class ExtractionService {

    public record Source(UUID warehouseId, String name, List<StoredProduct> products) {}

    private final WarehouseService warehouses;
    private final SalesCounters salesCounters;
    private final StockPlaces stock;

    ExtractionService(WarehouseService warehouses, SalesCounters salesCounters, StockPlaces stock) {
        this.warehouses = warehouses;
        this.salesCounters = salesCounters;
        this.stock = stock;
    }

    /** Almacenes activos de la sucursal con lo que se puede pedir de cada uno. */
    public List<Source> sources(UUID tenantId, UUID branchId) {
        return warehouses.list(tenantId, branchId).stream()
            .filter(place -> place.active() && place.type() == WarehouseType.STORAGE)
            .map(place -> new Source(place.id(), place.name(), stored(place)))
            .toList();
    }

    public ExtractionOrder prepare(UUID tenantId, UUID branchId, UUID sourceId, Map<UUID, BigDecimal> wanted) {
        Warehouse source = warehouses.get(tenantId, sourceId);
        if (!source.branchId().equals(branchId) || !source.active() || source.type() != WarehouseType.STORAGE) {
            throw new BusinessRuleException("Elige un almacén activo de esta sucursal");
        }
        Map<UUID, ExtractionOrder.Available> stored = stored(source).stream()
            .collect(Collectors.toMap(
                StoredProduct::inventoryItemId,
                product -> new ExtractionOrder.Available(product.itemName(), product.unit(), product.quantity())));
        return ExtractionOrder.request(source.id(), source.name(), wanted, stored);
    }

    /** Se identifica con la autorización: repetir la aprobación no vuelve a mover. */
    public void execute(
        UUID tenantId, UUID branchId, ExtractionOrder order, UUID shiftId, UUID counterId,
        UUID authorizationId, UUID approvedBy
    ) {
        warehouses.transfer(
            tenantId,
            approvedBy,
            authorizationId,
            order.sourceWarehouseId(),
            counterId != null ? counterId : salesCounters.mainCounterOf(tenantId, branchId),
            order.lines().stream().map(line -> new TransferLine(line.itemId(), line.quantity())).toList(),
            "Extracción autorizada");
        stock.linkToShift(tenantId, authorizationId, shiftId, authorizationId);
    }

    private List<StoredProduct> stored(Warehouse place) {
        return stock.productsIn(place.tenantId(), place.branchId(), place.id()).stream()
            .filter(product -> product.quantity().signum() > 0)
            .toList();
    }
}
