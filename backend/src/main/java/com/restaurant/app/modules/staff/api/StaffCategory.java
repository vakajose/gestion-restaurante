package com.restaurant.app.modules.staff.api;

public enum StaffCategory {
    COACH("Instructor / Coach"),
    RECEPTIONIST("Recepción"),
    CASHIER("Caja / Mostrador"),
    OPERATIONS("Operaciones / Cocina"),
    CLEANING("Limpieza / Mantenimiento"),
    OTHER("Otro rol operativo");

    private final String displayName;

    StaffCategory(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
