package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
class InventoryRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(
        LifecycleEntityType.INVENTORY_ITEM,
        LifecycleEntityType.INVENTORY_CATEGORY
    );

    private final InventoryLifecycleService inventoryLifecycleService;
    private final InventoryCategoryLifecycleService categoryLifecycleService;

    InventoryRecycleBinContributor(
        InventoryLifecycleService inventoryLifecycleService,
        InventoryCategoryLifecycleService categoryLifecycleService
    ) {
        this.inventoryLifecycleService = inventoryLifecycleService;
        this.categoryLifecycleService = categoryLifecycleService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.INVENTORY;
    }

    @Override
    public Set<LifecycleEntityType> supportedTypes() {
        return SUPPORTED_TYPES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecycleBinItemDto> listArchived(UUID tenantId, LifecycleEntityType typeFilter, String query) {
        if (typeFilter != null && !SUPPORTED_TYPES.contains(typeFilter)) {
            return List.of();
        }
        List<RecycleBinItemDto> result = new ArrayList<>();
        if (typeFilter == null || typeFilter == LifecycleEntityType.INVENTORY_ITEM) {
            inventoryLifecycleService.listArchived(tenantId, query).stream()
                .map(item -> new RecycleBinItemDto(
                    RecycleBinModule.INVENTORY,
                    RecycleBinModule.INVENTORY.displayName(),
                    LifecycleEntityType.INVENTORY_ITEM,
                    "Ítem de Inventario",
                    item.id(),
                    item.code(),
                    item.name(),
                    item.categoryName(),
                    item.deletedAt(),
                    item.deletedBy(),
                    null,
                    true,
                    null
                ))
                .forEach(result::add);
        }
        if (typeFilter == null || typeFilter == LifecycleEntityType.INVENTORY_CATEGORY) {
            categoryLifecycleService.listArchived(tenantId, query).stream()
                .map(cat -> new RecycleBinItemDto(
                    RecycleBinModule.INVENTORY,
                    RecycleBinModule.INVENTORY.displayName(),
                    LifecycleEntityType.INVENTORY_CATEGORY,
                    "Categoría de Inventario",
                    cat.id(),
                    cat.code(),
                    cat.name(),
                    null,
                    cat.deletedAt(),
                    cat.deletedBy(),
                    null,
                    true,
                    null
                ))
                .forEach(result::add);
        }
        return result;
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType == LifecycleEntityType.INVENTORY_ITEM) {
            inventoryLifecycleService.restore(tenantId, actorId, actorUsername, entityId);
            return;
        }
        if (entityType == LifecycleEntityType.INVENTORY_CATEGORY) {
            categoryLifecycleService.restore(tenantId, actorId, actorUsername, entityId);
            return;
        }
        throw new IllegalArgumentException("Tipo no soportado en Papelera de Inventario: " + entityType);
    }
}
