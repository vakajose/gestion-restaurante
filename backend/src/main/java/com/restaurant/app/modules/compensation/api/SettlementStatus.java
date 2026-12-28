package com.restaurant.app.modules.compensation.api;

public enum SettlementStatus {
    DRAFT("Borrador"),
    APPROVED("Pendiente de pago"),
    PAID("Pagado"),
    VOIDED("Anulado");

    private final String displayName;

    SettlementStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
