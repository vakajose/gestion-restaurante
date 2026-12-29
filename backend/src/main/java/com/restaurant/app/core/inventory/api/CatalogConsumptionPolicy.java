package com.restaurant.app.core.inventory.api;

/**
 * Politica agnostica de deduccion de stock para cualquier rubro.
 */
public enum CatalogConsumptionPolicy {
    BOM_RECIPE,
    DIRECT_UNIT,
    NO_INVENTORY,
    MANUAL_ISOLATED
}
