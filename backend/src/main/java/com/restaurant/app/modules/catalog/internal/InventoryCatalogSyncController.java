package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.inventory.api.CatalogBridgePort;
import com.restaurant.app.core.inventory.api.CreateDirectSellableInventoryCommand;
import com.restaurant.app.core.inventory.api.InventoryBridgePort;
import com.restaurant.app.core.inventory.api.InventoryItemRef;
import com.restaurant.app.core.inventory.api.InventoryItemSnapshot;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/catalog/sync")
class InventoryCatalogSyncController {

    private final DishRepository dishRepository;
    private final CatalogBridgePort catalogBridgePort;
    private final ObjectProvider<InventoryBridgePort> inventoryBridgeProvider;
    private final CatalogCacheSupport catalogCacheSupport;

    InventoryCatalogSyncController(
        DishRepository dishRepository,
        CatalogBridgePort catalogBridgePort,
        ObjectProvider<InventoryBridgePort> inventoryBridgeProvider,
        CatalogCacheSupport catalogCacheSupport
    ) {
        this.dishRepository = dishRepository;
        this.catalogBridgePort = catalogBridgePort;
        this.inventoryBridgeProvider = inventoryBridgeProvider;
        this.catalogCacheSupport = catalogCacheSupport;
    }

    @GetMapping("/unlinked-inventory")
    @PreAuthorize("hasAnyAuthority('catalog:read', 'catalog:write', 'inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<UnlinkedInventoryItemDto>> listUnlinkedInventory() {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        InventoryBridgePort inventoryBridge = inventoryBridgeProvider != null
            ? inventoryBridgeProvider.getIfAvailable()
            : null;
        if (inventoryBridge == null) {
            return ResponseEntity.ok(List.of());
        }

        Set<UUID> linkedIds = catalogBridgePort.findLinkedInventoryItemIds(tenantId);
        List<InventoryItemSnapshot> items = inventoryBridge.listActiveInventorySnapshots(tenantId);
        List<UnlinkedInventoryItemDto> result = items.stream()
            .filter(i -> i.id() != null && !linkedIds.contains(i.id()))
            .map(i -> new UnlinkedInventoryItemDto(
                i.id(),
                i.code(),
                i.name(),
                i.unit(),
                i.itemNature() != null ? i.itemNature() : "RAW_MATERIAL",
                i.baseUnitCost() != null ? i.baseUnitCost() : BigDecimal.ZERO,
                i.currentStock() != null ? i.currentStock() : BigDecimal.ZERO
            ))
            .toList();
        return ResponseEntity.ok(result);
    }

    @PostMapping("/publish-from-inventory")
    @PreAuthorize("hasAnyAuthority('catalog:write', 'inventory:adjust', 'inventory:stock_initial', 'inventory:purchase') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    @Transactional
    public ResponseEntity<SyncBatchResultDto> publishFromInventory(
        @RequestBody PublishFromInventoryRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID branchId = request != null && request.branchId() != null
            ? request.branchId()
            : TenantContextHolder.getBranchId();
        if (request == null || request.items() == null || request.items().isEmpty()) {
            return ResponseEntity.ok(new SyncBatchResultDto(0, 0, List.of("Debe seleccionar al menos un artículo.")));
        }

        InventoryBridgePort inventoryBridge = inventoryBridgeProvider != null
            ? inventoryBridgeProvider.getIfAvailable()
            : null;
        if (inventoryBridge == null) {
            return ResponseEntity.ok(new SyncBatchResultDto(0, 0, List.of("El módulo de inventario no está disponible.")));
        }

        List<UUID> requestedIds = request.items().stream()
            .map(PublishFromInventoryLine::inventoryItemId)
            .filter(Objects::nonNull)
            .toList();
        Map<UUID, InventoryItemSnapshot> snapshots = inventoryBridge.getInventorySnapshots(tenantId, requestedIds);
        Set<UUID> alreadyLinked = catalogBridgePort.findLinkedInventoryItemIds(tenantId);

        int created = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        for (PublishFromInventoryLine line : request.items()) {
            if (line == null || line.inventoryItemId() == null) {
                errors.add("Línea sin identificador de artículo.");
                continue;
            }
            InventoryItemSnapshot snap = snapshots.get(line.inventoryItemId());
            if (snap == null) {
                errors.add("No se encontró el artículo de inventario " + line.inventoryItemId() + ".");
                continue;
            }
            if (alreadyLinked.contains(snap.id())) {
                skipped++;
                continue;
            }
            if (line.salePrice() == null || line.salePrice().compareTo(BigDecimal.ZERO) <= 0) {
                errors.add(snap.code() + ": el precio de venta debe ser mayor a 0.");
                continue;
            }
            Optional<UUID> dishIdOpt = catalogBridgePort.createDirectSellableFromInventory(
                tenantId,
                null,
                snap.id(),
                snap.code(),
                snap.name(),
                line.categoryId(),
                line.salePrice()
            );
            if (dishIdOpt.isPresent()) {
                created++;
                alreadyLinked.add(snap.id());
            } else {
                skipped++;
            }
        }

        if (created > 0 && catalogCacheSupport != null) {
            catalogCacheSupport.evictTenantOrBranch(tenantId, branchId);
        }
        return ResponseEntity.ok(new SyncBatchResultDto(created, skipped, errors));
    }

    @GetMapping("/unlinked-catalog")
    @PreAuthorize("hasAnyAuthority('catalog:read', 'catalog:write', 'inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<UnlinkedCatalogItemDto>> listUnlinkedCatalog() {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<Dish> dishes = dishRepository.findByTenantIdOrderByNameAsc(tenantId);
        List<UnlinkedCatalogItemDto> result = dishes.stream()
            .filter(d -> d.isActive()
                && d.getItemType() == CatalogItemType.PHYSICAL_PRODUCT
                && d.getInventoryItemId() == null)
            .map(d -> new UnlinkedCatalogItemDto(
                d.getId(),
                d.getCode(),
                d.getName(),
                d.getCategoryId(),
                d.getSalePrice() != null ? d.getSalePrice() : BigDecimal.ZERO
            ))
            .collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    @PostMapping("/link-to-inventory")
    @PreAuthorize("hasAnyAuthority('catalog:write', 'inventory:adjust', 'inventory:stock_initial', 'inventory:purchase') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    @Transactional
    public ResponseEntity<SyncBatchResultDto> linkToInventory(
        @RequestBody LinkToInventoryRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID branchId = request != null && request.branchId() != null
            ? request.branchId()
            : TenantContextHolder.getBranchId();
        if (request == null || request.items() == null || request.items().isEmpty()) {
            return ResponseEntity.ok(new SyncBatchResultDto(0, 0, List.of("Debe seleccionar al menos un producto.")));
        }

        InventoryBridgePort inventoryBridge = inventoryBridgeProvider != null
            ? inventoryBridgeProvider.getIfAvailable()
            : null;
        if (inventoryBridge == null) {
            return ResponseEntity.ok(new SyncBatchResultDto(0, 0, List.of("El módulo de inventario no está disponible.")));
        }

        int created = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        for (LinkToInventoryLine line : request.items()) {
            if (line == null || line.dishId() == null) {
                errors.add("Línea sin identificador de producto.");
                continue;
            }
            Optional<Dish> dishOpt = dishRepository.findByIdAndTenantId(line.dishId(), tenantId);
            if (dishOpt.isEmpty() || dishOpt.get().isDeleted()) {
                errors.add("No se encontró el producto de catálogo " + line.dishId() + ".");
                continue;
            }
            Dish dish = dishOpt.get();
            if (dish.getItemType() != CatalogItemType.PHYSICAL_PRODUCT) {
                errors.add(dish.getCode() + ": solo productos físicos pueden vincularse directo a inventario.");
                continue;
            }
            if (dish.getInventoryItemId() != null) {
                skipped++;
                continue;
            }
            String unit = (line.unit() != null && !line.unit().isBlank()) ? line.unit().trim() : "UNIT";
            BigDecimal initialStock = line.initialStock() != null ? line.initialStock() : BigDecimal.ZERO;
            BigDecimal unitCost = line.unitCost() != null ? line.unitCost() : BigDecimal.ZERO;
            Optional<InventoryItemRef> refOpt = inventoryBridge.createDirectSellableInventory(
                new CreateDirectSellableInventoryCommand(
                    tenantId,
                    branchId,
                    dish.getId(),
                    dish.getCode(),
                    dish.getName(),
                    unit,
                    initialStock,
                    BigDecimal.ZERO,
                    unitCost
                )
            );
            if (refOpt.isPresent()) {
                dish.setInventoryItemId(refOpt.get().id());
                dish.setInventoryStrategy(InventoryStrategy.DISH_AS_INVENTORY_UNIT);
                dish.setInventoryQtyPerSale(BigDecimal.ONE);
                dishRepository.save(dish);
                created++;
            } else {
                skipped++;
            }
        }

        if (created > 0 && catalogCacheSupport != null) {
            catalogCacheSupport.evictTenantOrBranch(tenantId, branchId);
        }
        return ResponseEntity.ok(new SyncBatchResultDto(created, skipped, errors));
    }

    record UnlinkedInventoryItemDto(
        UUID inventoryItemId,
        String code,
        String name,
        String unit,
        String itemNature,
        BigDecimal baseUnitCost,
        BigDecimal currentStock
    ) {
    }

    record PublishFromInventoryRequest(
        UUID branchId,
        List<PublishFromInventoryLine> items
    ) {
    }

    record PublishFromInventoryLine(
        UUID inventoryItemId,
        UUID categoryId,
        BigDecimal salePrice
    ) {
    }

    record UnlinkedCatalogItemDto(
        UUID dishId,
        String code,
        String name,
        UUID categoryId,
        BigDecimal basePrice
    ) {
    }

    record LinkToInventoryRequest(
        UUID branchId,
        List<LinkToInventoryLine> items
    ) {
    }

    record LinkToInventoryLine(
        UUID dishId,
        String unit,
        BigDecimal initialStock,
        BigDecimal unitCost
    ) {
    }

    record SyncBatchResultDto(
        int created,
        int skipped,
        List<String> errors
    ) {
    }
}
