package com.restaurant.app.modules.finance.internal.domain;

import java.math.BigDecimal;

/** Arqueo: lo esperado, lo contado y su diferencia. Solo se completa al confirmar el conteo. */
public record CashCount(BigDecimal expected, BigDecimal actual, BigDecimal difference) {

    public static final CashCount PENDING = new CashCount(null, null, null);

    /** Avance sin confirmar: el conteo es ciego y no lleva lo esperado. */
    static CashCount draft(BigDecimal counted) {
        return new CashCount(null, counted == null ? null : Money.of(counted), null);
    }

    static CashCount of(BigDecimal expected, BigDecimal counted) {
        BigDecimal actual = Money.of(counted);
        return new CashCount(expected, actual, Money.of(actual.subtract(expected)));
    }
}
