package com.restaurant.app.modules.company.api;

public record VerticalCapabilitiesDto(
    boolean hasRecipes,
    boolean hasDailyMenus,
    boolean hasModifiers,
    boolean hasServiceModalities,
    boolean hasKitchenComanda,
    boolean hasDirectInventory,
    boolean hasCustomers,
    boolean hasSubscriptions,
    boolean hasAccessControl
) {
}
