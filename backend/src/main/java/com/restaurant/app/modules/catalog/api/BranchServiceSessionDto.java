package com.restaurant.app.modules.catalog.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record BranchServiceSessionDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    LocalDate serviceDate,
    String menuMode,
    UUID dailyMenuId,
    String dailyMenuName,
    String status,
    UUID configuredBy,
    String notes,
    Instant createdAt,
    Instant activatedAt,
    Instant closedAt,
    ShiftMenuDto shiftMenu,
    List<UUID> menuIds,
    List<String> menuNames
) {
    public BranchServiceSessionDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        LocalDate serviceDate,
        String menuMode,
        UUID dailyMenuId,
        String dailyMenuName,
        String status,
        UUID configuredBy,
        String notes,
        Instant createdAt,
        Instant activatedAt,
        Instant closedAt,
        ShiftMenuDto shiftMenu
    ) {
        this(
            id, tenantId, branchId, serviceDate, menuMode, dailyMenuId, dailyMenuName,
            status, configuredBy, notes, createdAt, activatedAt, closedAt, shiftMenu,
            dailyMenuId != null ? List.of(dailyMenuId) : List.of(),
            dailyMenuName != null && !dailyMenuName.isBlank() ? List.of(dailyMenuName) : List.of()
        );
    }

    public BranchServiceSessionDto {
        menuIds = menuIds != null ? List.copyOf(menuIds) : (dailyMenuId != null ? List.of(dailyMenuId) : List.of());
        menuNames = menuNames != null
            ? List.copyOf(menuNames)
            : (dailyMenuName != null && !dailyMenuName.isBlank() ? List.of(dailyMenuName) : List.of());
    }
}
