package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.lifecycle.api.ArchivedEntityDto;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class CatalogRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(
        LifecycleEntityType.DISH,
        LifecycleEntityType.COMBO,
        LifecycleEntityType.CATEGORY,
        LifecycleEntityType.INGREDIENT,
        LifecycleEntityType.MODIFIER_GROUP,
        LifecycleEntityType.DAILY_MENU
    );

    private final CatalogLifecycleService catalogLifecycleService;

    CatalogRecycleBinContributor(CatalogLifecycleService catalogLifecycleService) {
        this.catalogLifecycleService = catalogLifecycleService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.CATALOG;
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
        List<ArchivedEntityDto> archived = catalogLifecycleService.listArchived(tenantId, typeFilter, query);
        return archived.stream()
            .map(item -> {
                Optional<String> conflict = catalogLifecycleService.findRestoreConflictReason(
                    tenantId, item.entityType(), item.id()
                );
                return new RecycleBinItemDto(
                    RecycleBinModule.CATALOG,
                    RecycleBinModule.CATALOG.displayName(),
                    item.entityType(),
                    resolveEntityTypeLabel(item.entityType()),
                    item.id(),
                    item.code(),
                    item.name(),
                    item.categoryName(),
                    item.deletedAt(),
                    item.deletedBy(),
                    null,
                    conflict.isEmpty(),
                    conflict.orElse(null)
                );
            })
            .toList();
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (!SUPPORTED_TYPES.contains(entityType)) {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Catálogo: " + entityType);
        }
        catalogLifecycleService.restore(tenantId, actorId, actorUsername, entityType, entityId);
    }

    private String resolveEntityTypeLabel(LifecycleEntityType entityType) {
        return switch (entityType) {
            case DISH -> "Vendible / Producto";
            case COMBO -> "Combo";
            case CATEGORY -> "Categoría";
            case INGREDIENT -> "Materia Prima";
            case MODIFIER_GROUP -> "Complemento";
            case DAILY_MENU -> "Lista de Venta";
            default -> entityType.name();
        };
    }
}
