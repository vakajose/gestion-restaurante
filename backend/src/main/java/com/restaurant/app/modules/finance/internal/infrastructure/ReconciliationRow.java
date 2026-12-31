package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.domain.Reconciliation;
import com.restaurant.app.modules.finance.internal.domain.ReconciliationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Cuadre de un turno; la clave de la fila es su tipo (caja o mostrador). */
@Embeddable
record ReconciliationRow(
    @Column(name = "status", nullable = false, length = 15) String status,
    @Column(name = "cashier_notes") String cashierNotes,
    @Column(name = "return_reason") String returnReason
) {
    static ReconciliationRow of(Reconciliation reconciliation) {
        return new ReconciliationRow(
            reconciliation.status().name(), reconciliation.cashierNotes(), reconciliation.returnReason()
        );
    }

    Reconciliation toDomain() {
        return new Reconciliation(ReconciliationStatus.valueOf(status), cashierNotes, returnReason);
    }
}
