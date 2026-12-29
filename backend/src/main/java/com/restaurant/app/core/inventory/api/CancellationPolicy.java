package com.restaurant.app.core.inventory.api;

/**
 * Politica de tratamiento de stock ante cancelaciones/devoluciones segun rubro o item.
 */
public enum CancellationPolicy {
    KITCHEN_PREP_CHECK,
    RESTOCK_OR_DAMAGE,
    NO_PHYSICAL_IMPACT
}
