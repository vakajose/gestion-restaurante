package com.restaurant.app.modules.catalog.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DailyMenuDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String name,
    String description,
    String dayOfWeek,
    PriceMode priceMode,
    BigDecimal packagePrice,
    boolean isTemplate,
    boolean isActive,
    Instant createdAt,
    Instant updatedAt,
    Long version,
    List<DailyMenuItemDto> items,
    List<UUID> comboIds,
    boolean isFullCatalog,
    String defaultDayOfWeek,
    boolean isDefaultForToday,
    List<String> defaultDaysOfWeek,
    SalesListSelectionMode selectionMode,
    List<SalesListRuleDto> rules,
    int resolvedItemCount
) {
    public DailyMenuDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt,
        Long version,
        List<DailyMenuItemDto> items
    ) {
        this(
            id, tenantId, branchId, name, description, dayOfWeek, priceMode, packagePrice,
            isTemplate, isActive, createdAt, updatedAt, version, items, List.of(), false, null, false, List.of(),
            SalesListSelectionMode.INCLUDE, List.of(), items != null ? items.size() : 0
        );
    }

    public DailyMenuDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt,
        Long version,
        List<DailyMenuItemDto> items,
        List<UUID> comboIds
    ) {
        this(
            id, tenantId, branchId, name, description, dayOfWeek, priceMode, packagePrice,
            isTemplate, isActive, createdAt, updatedAt, version, items, comboIds, false, null, false, List.of(),
            SalesListSelectionMode.INCLUDE, List.of(), items != null ? items.size() : 0
        );
    }

    public DailyMenuDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt,
        Long version,
        List<DailyMenuItemDto> items,
        List<UUID> comboIds,
        boolean isFullCatalog,
        String defaultDayOfWeek
    ) {
        this(
            id, tenantId, branchId, name, description, dayOfWeek, priceMode, packagePrice,
            isTemplate, isActive, createdAt, updatedAt, version, items, comboIds, isFullCatalog,
            defaultDayOfWeek, false, defaultDayOfWeek != null && !defaultDayOfWeek.isBlank() ? List.of(defaultDayOfWeek) : List.of(),
            SalesListSelectionMode.INCLUDE, List.of(), items != null ? items.size() : 0
        );
    }

    public DailyMenuDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt,
        Long version,
        List<DailyMenuItemDto> items,
        List<UUID> comboIds,
        boolean isFullCatalog,
        String defaultDayOfWeek,
        boolean isDefaultForToday
    ) {
        this(
            id, tenantId, branchId, name, description, dayOfWeek, priceMode, packagePrice,
            isTemplate, isActive, createdAt, updatedAt, version, items, comboIds, isFullCatalog,
            defaultDayOfWeek, isDefaultForToday,
            defaultDayOfWeek != null && !defaultDayOfWeek.isBlank() ? List.of(defaultDayOfWeek) : List.of(),
            SalesListSelectionMode.INCLUDE, List.of(), items != null ? items.size() : 0
        );
    }

    public DailyMenuDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt,
        Long version,
        List<DailyMenuItemDto> items,
        List<UUID> comboIds,
        boolean isFullCatalog,
        String defaultDayOfWeek,
        boolean isDefaultForToday,
        List<String> defaultDaysOfWeek
    ) {
        this(
            id, tenantId, branchId, name, description, dayOfWeek, priceMode, packagePrice,
            isTemplate, isActive, createdAt, updatedAt, version, items, comboIds, isFullCatalog,
            defaultDayOfWeek, isDefaultForToday, defaultDaysOfWeek,
            SalesListSelectionMode.INCLUDE, List.of(), items != null ? items.size() : 0
        );
    }

    public DailyMenuDto {
        items = items != null ? List.copyOf(items) : List.of();
        comboIds = comboIds != null ? List.copyOf(comboIds) : List.of();
        defaultDaysOfWeek = defaultDaysOfWeek != null
            ? List.copyOf(defaultDaysOfWeek)
            : (defaultDayOfWeek != null && !defaultDayOfWeek.isBlank() ? List.of(defaultDayOfWeek) : List.of());
        selectionMode = selectionMode != null ? selectionMode : SalesListSelectionMode.INCLUDE;
        rules = rules != null ? List.copyOf(rules) : List.of();
    }
}
