package com.restaurant.app.modules.scheduling.api;

public enum SchedulingStatus {
    ACTIVE("Activo"),
    INACTIVE("Inactivo");

    private final String displayName;

    SchedulingStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
