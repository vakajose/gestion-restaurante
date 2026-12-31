package com.restaurant.app.modules.finance.internal.domain;

public enum ShiftStatus {
    OPEN,
    CLOSING,
    IN_REVIEW,
    RETURNED,
    CONSOLIDATED;

    /** Todavía ocupa la caja: impide abrir otro turno en su lugar. */
    public boolean occupiesDrawer() {
        return this == OPEN || this == CLOSING;
    }
}
