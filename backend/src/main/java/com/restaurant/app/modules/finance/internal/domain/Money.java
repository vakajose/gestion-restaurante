package com.restaurant.app.modules.finance.internal.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Importes en dos decimales; un importe ausente vale cero. */
final class Money {

    static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private Money() {}

    static BigDecimal of(BigDecimal amount) {
        return amount == null ? ZERO : amount.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal orZero(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }
}
