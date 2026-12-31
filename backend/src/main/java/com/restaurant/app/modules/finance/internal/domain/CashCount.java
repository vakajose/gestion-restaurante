package com.restaurant.app.modules.finance.internal.domain;

import java.math.BigDecimal;

/** Arqueo: lo esperado, lo contado y su diferencia. Vacío mientras el turno está abierto. */
public record CashCount(BigDecimal expected, BigDecimal actual, BigDecimal difference) {

    public static final CashCount PENDING = new CashCount(null, null, null);

    static CashCount of(BigDecimal expected, BigDecimal counted) {
        BigDecimal actual = Money.of(counted);
        return new CashCount(expected, actual, Money.of(actual.subtract(expected)));
    }
}
