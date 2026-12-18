package com.restaurant.app.modules.scheduling.api;

public enum ShiftCoverageStatus {
    SCHEDULED("Programado"),
    COVERED("Cubierto"),
    SUBSTITUTED("Suplencia"),
    ABSENT("Ausencia"),
    CANCELLED("Cancelado");

    private final String displayName;

    ShiftCoverageStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public boolean countsAsWorkedShift() {
        return this == SCHEDULED || this == COVERED || this == SUBSTITUTED;
    }
}
