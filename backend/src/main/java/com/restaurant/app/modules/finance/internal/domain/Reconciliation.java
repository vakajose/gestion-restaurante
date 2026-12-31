package com.restaurant.app.modules.finance.internal.domain;

/** Avance de un cuadre: nota del cajero y, si se devolvió, el motivo. */
public record Reconciliation(ReconciliationStatus status, String cashierNotes, String returnReason) {

    public static final Reconciliation PENDING = new Reconciliation(ReconciliationStatus.PENDING, null, null);

    static Reconciliation draft(String cashierNotes) {
        return new Reconciliation(ReconciliationStatus.PENDING, Text.trimToNull(cashierNotes), null);
    }

    static Reconciliation confirmed(String cashierNotes) {
        return new Reconciliation(ReconciliationStatus.CONFIRMED, Text.trimToNull(cashierNotes), null);
    }

    Reconciliation returned(String reason) {
        return new Reconciliation(ReconciliationStatus.RETURNED, cashierNotes, reason);
    }
}
