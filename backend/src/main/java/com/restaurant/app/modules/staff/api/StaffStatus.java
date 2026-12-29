package com.restaurant.app.modules.staff.api;

public enum StaffStatus {
    ACTIVE("Activo"),
    INACTIVE("Inactivo");

    private final String displayName;

    StaffStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
