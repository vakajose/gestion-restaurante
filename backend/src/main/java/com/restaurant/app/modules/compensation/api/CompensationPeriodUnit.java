package com.restaurant.app.modules.compensation.api;

public enum CompensationPeriodUnit {
    DAILY("Diario"),
    WEEKLY("Semanal"),
    BIWEEKLY("Quincenal"),
    MONTHLY("Mensual");

    private final String displayName;

    CompensationPeriodUnit(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
