package com.restaurant.app.core.entitlements.api;

public enum QuotaResource {
    BRANCHES("Sucursales activas"),
    USERS("Usuarios activos"),
    DISHES("Productos / Servicios del catálogo"),
    INVENTORY_ITEMS("Ítems de inventario"),
    MONTHLY_ORDERS("Órdenes mensuales");

    private final String displayName;

    QuotaResource(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
