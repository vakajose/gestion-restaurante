package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
class InventoryRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(
        LifecycleEntityType.INVENTORY_ITEM
    );

    private final InventoryLifecycleService inventoryLifecycleService;

    InventoryRecycleBinContributor(InventoryLifecycleService inventoryLifecycleService) {
        this.inventoryLifecycleService = inventoryLifecycleService;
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
        return inventoryLifecycleService.listArchived(tenantId, query).stream()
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
            .toList();
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType != LifecycleEntityType.INVENTORY_ITEM) {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Inventario: " + entityType);
        }
        inventoryLifecycleService.restore(tenantId, actorId, actorUsername, entityId);
    }
}
