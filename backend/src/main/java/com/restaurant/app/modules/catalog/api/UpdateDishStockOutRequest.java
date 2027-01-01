package com.restaurant.app.modules.catalog.api;

/** Ajuste del producto a la política al agotarse: true avisa y permite, false bloquea, null hereda. */
public record UpdateDishStockOutRequest(Boolean allowNegativeStock) {
}
