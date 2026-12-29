package com.restaurant.app.core.inventory.api;

/**
 * Disposicion fisica de stock aplicada tras una cancelacion o devolucion.
 */
public enum CancellationStockDisposition {
    WASTE,
    RESTOCK,
    NONE
}
