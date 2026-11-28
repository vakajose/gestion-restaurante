package com.restaurant.app.modules.catalog.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record CreateDailyMenuRequest(
    UUID branchId,

    @NotBlank(message = "El nombre del menú es obligatorio")
    String name,

    String description,

    String dayOfWeek,

    @NotNull(message = "El modo de precio es obligatorio")
    PriceMode priceMode,

    BigDecimal packagePrice,

    boolean isTemplate,

    @Valid
    List<CreateDailyMenuItemRequest> items,

    List<UUID> comboIds,

    String defaultDayOfWeek,

    List<String> defaultDaysOfWeek,

    Boolean replaceDefaultDayConflicts,

    SalesListSelectionMode selectionMode,

    List<SalesListRuleDto> rules
) {
    public CreateDailyMenuRequest(
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        List<CreateDailyMenuItemRequest> items
    ) {
        this(
            branchId, name, description, dayOfWeek, priceMode, packagePrice, isTemplate,
            items, List.of(), null, null, false, SalesListSelectionMode.INCLUDE, List.of()
        );
    }

    public CreateDailyMenuRequest(
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        List<CreateDailyMenuItemRequest> items,
        List<UUID> comboIds
    ) {
        this(
            branchId, name, description, dayOfWeek, priceMode, packagePrice, isTemplate,
            items, comboIds, null, null, false, SalesListSelectionMode.INCLUDE, List.of()
        );
    }

    public CreateDailyMenuRequest(
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        List<CreateDailyMenuItemRequest> items,
        List<UUID> comboIds,
        String defaultDayOfWeek
    ) {
        this(
            branchId, name, description, dayOfWeek, priceMode, packagePrice, isTemplate,
            items, comboIds, defaultDayOfWeek, null, false, SalesListSelectionMode.INCLUDE, List.of()
        );
    }

    public CreateDailyMenuRequest(
        UUID branchId,
        String name,
        String description,
        String dayOfWeek,
        PriceMode priceMode,
        BigDecimal packagePrice,
        boolean isTemplate,
        List<CreateDailyMenuItemRequest> items,
        List<UUID> comboIds,
        String defaultDayOfWeek,
        List<String> defaultDaysOfWeek,
        Boolean replaceDefaultDayConflicts
    ) {
        this(
            branchId, name, description, dayOfWeek, priceMode, packagePrice, isTemplate,
            items, comboIds, defaultDayOfWeek, defaultDaysOfWeek, replaceDefaultDayConflicts,
            SalesListSelectionMode.INCLUDE, List.of()
        );
    }

    public CreateDailyMenuRequest {
        items = items != null ? List.copyOf(items) : List.of();
        comboIds = comboIds != null ? comboIds.stream().filter(Objects::nonNull).toList() : List.of();
        defaultDaysOfWeek = defaultDaysOfWeek != null
            ? defaultDaysOfWeek.stream().filter(Objects::nonNull).toList()
            : null;
        rules = rules != null ? rules.stream().filter(Objects::nonNull).toList() : List.of();
    }

    public SalesListSelectionMode resolvedSelectionMode() {
        return selectionMode != null ? selectionMode : SalesListSelectionMode.INCLUDE;
    }

    public List<SalesListRuleDto> resolvedRules() {
        return rules != null ? rules : List.of();
    }
}
