package com.restaurant.app.modules.compensation.api;

public enum SettlementItemType {
    SHIFT_EVALUATION("Evaluación de turno"),
    FIXED_PERIOD("Monto fijo por período"),
    MANUAL_ADJUSTMENT("Ajuste manual"),
    LEGACY_COMMISSION("Comisión histórica migrada");

    private final String displayName;

    SettlementItemType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
