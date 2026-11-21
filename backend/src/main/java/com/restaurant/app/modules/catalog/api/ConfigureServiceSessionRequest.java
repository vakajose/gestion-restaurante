package com.restaurant.app.modules.catalog.api;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record ConfigureServiceSessionRequest(
    @NotNull(message = "El branchId es obligatorio")
    UUID branchId,
    String menuMode,
    UUID dailyMenuId,
    Map<UUID, Integer> customQuotas,
    List<UUID> unlimitedDishIds,
    String notes,
    List<UUID> menuIds
) {
    public ConfigureServiceSessionRequest(
        UUID branchId,
        String menuMode,
        UUID dailyMenuId,
        Map<UUID, Integer> customQuotas,
        List<UUID> unlimitedDishIds,
        String notes
    ) {
        this(
            branchId,
            menuMode,
            dailyMenuId,
            customQuotas,
            unlimitedDishIds,
            notes,
            dailyMenuId != null ? List.of(dailyMenuId) : List.of()
        );
    }

    public ConfigureServiceSessionRequest {
        customQuotas = customQuotas != null ? Map.copyOf(customQuotas) : Map.of();
        unlimitedDishIds = unlimitedDishIds != null ? List.copyOf(unlimitedDishIds) : List.of();
        menuIds = menuIds != null
            ? menuIds.stream().filter(Objects::nonNull).distinct().toList()
            : (dailyMenuId != null ? List.of(dailyMenuId) : List.of());
    }

    public List<UUID> resolvedMenuIds() {
        if (menuIds != null && !menuIds.isEmpty()) {
            return menuIds;
        }
        return dailyMenuId != null ? List.of(dailyMenuId) : List.of();
    }

    public String resolvedMenuMode() {
        return (menuMode != null && !menuMode.isBlank()) ? menuMode.trim().toUpperCase() : "FULL_CATALOG";
    }
}
