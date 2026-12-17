package com.restaurant.app.core.lifecycle.api;

public enum RecycleBinModule {
    CATALOG("Catálogo"),
    INVENTORY("Inventario"),
    CUSTOMERS("Clientes y Socios"),
    SUBSCRIPTIONS("Suscripciones"),
    COACHES("Coaches"),
    STAFF("Personal"),
    SCHEDULING("Horarios y Turnos"),
    COMMERCIAL("Precios y Promociones"),
    SECURITY("Usuarios y Roles"),
    REPORTING("Plantillas de Impresión");

    private final String displayName;

    RecycleBinModule(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
