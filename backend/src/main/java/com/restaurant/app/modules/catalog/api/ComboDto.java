package com.restaurant.app.modules.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ComboDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID categoryId,
    String code,
    String name,
    String description,
    BigDecimal basePrice,
    boolean isActive,
    List<ComboItemDto> items,
    List<ModifierGroupDto> modifierGroups,
    int sortOrder
) {
    public ComboDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID categoryId,
        String code,
        String name,
        String description,
        BigDecimal basePrice,
        boolean isActive,
        List<ComboItemDto> items,
        List<ModifierGroupDto> modifierGroups
    ) {
        this(id, tenantId, branchId, categoryId, code, name, description, basePrice, isActive, items, modifierGroups, 0);
    }

    public ComboDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID categoryId,
        String code,
        String name,
        String description,
        BigDecimal basePrice,
        boolean isActive,
        List<ComboItemDto> items
    ) {
        this(id, tenantId, branchId, categoryId, code, name, description, basePrice, isActive, items, List.of(), 0);
    }

    public ComboDto {
        items = items != null ? List.copyOf(items) : List.of();
        modifierGroups = modifierGroups != null ? List.copyOf(modifierGroups) : List.of();
    }
}
