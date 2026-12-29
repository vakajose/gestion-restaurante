package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.ComboItemDto;
import com.restaurant.app.modules.catalog.api.ComboItemOptionDto;
import com.restaurant.app.modules.catalog.api.ModifierDto;
import com.restaurant.app.modules.catalog.api.ModifierGroupDto;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class CatalogMapper {

    private CatalogMapper() {
    }

    static List<ModifierGroupDto> toModifierGroupDtos(Collection<ModifierGroup> groups) {
        if (groups == null || groups.isEmpty()) {
            return List.of();
        }
        return groups.stream().map(CatalogMapper::toModifierGroupDto).toList();
    }

    static ModifierGroupDto toModifierGroupDto(ModifierGroup mg) {
        List<ModifierDto> modifierDtos = mg.getModifiers().stream()
            .map(m -> new ModifierDto(
                m.getId(),
                m.getName(),
                m.getAdditionalPrice(),
                m.getInventoryItemId(),
                m.getQuantityConsumed(),
                m.isActive(),
                m.getSortOrder()
            ))
            .toList();

        return new ModifierGroupDto(
            mg.getId(),
            mg.getName(),
            mg.getMinSelectable(),
            mg.getMaxSelectable(),
            mg.isRequired(),
            modifierDtos,
            mg.isActive()
        );
    }

    static ComboDto toComboDto(Combo combo, Map<UUID, String> dishNames, Map<UUID, String> categoryNames) {
        List<ComboItemDto> itemDtos = combo.getItems().stream()
            .sorted(Comparator.comparingInt(ComboItem::getSortOrder))
            .map(item -> {
                List<ComboItemOptionDto> optDtos = item.getOptions().stream()
                    .map(opt -> new ComboItemOptionDto(
                        opt.getId(),
                        opt.getDishId(),
                        dishNames.getOrDefault(opt.getDishId(), "Plato"),
                        opt.getPriceAdjustment(),
                        opt.isDefault()
                    ))
                    .toList();

                String defaultDishName = item.getDefaultDishId() != null
                    ? dishNames.getOrDefault(item.getDefaultDishId(), null)
                    : null;

                String categoryName = item.getCategoryId() != null
                    ? categoryNames.getOrDefault(item.getCategoryId(), null)
                    : null;

                return new ComboItemDto(
                    item.getId(),
                    item.getName(),
                    item.getSelectionMode(),
                    item.isRequired(),
                    item.getDefaultDishId(),
                    defaultDishName,
                    item.getQuantity(),
                    item.getSortOrder(),
                    optDtos,
                    item.getSelectionSource(),
                    item.getCourseType(),
                    item.getCategoryId(),
                    categoryName,
                    item.getMinSelections(),
                    item.getMaxSelections()
                );
            })
            .toList();

        List<ModifierGroupDto> modifierGroupDtos = combo.getModifierGroups().stream()
            .sorted(Comparator.comparingInt(ComboModifierGroup::getSortOrder))
            .map(ComboModifierGroup::getModifierGroup)
            .map(CatalogMapper::toModifierGroupDto)
            .toList();

        return new ComboDto(
            combo.getId(),
            combo.getTenantId(),
            combo.getBranchId(),
            combo.getCategoryId(),
            combo.getCode(),
            combo.getName(),
            combo.getDescription(),
            combo.getBasePrice(),
            combo.isActive(),
            itemDtos,
            modifierGroupDtos,
            combo.getSortOrder()
        );
    }
}
