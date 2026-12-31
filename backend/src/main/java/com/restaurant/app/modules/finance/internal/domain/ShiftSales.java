package com.restaurant.app.modules.finance.internal.domain;

import java.math.BigDecimal;
import java.util.Locale;

/** Ventas acumuladas en el turno; QR y transferencia comparten total. */
public record ShiftSales(BigDecimal cash, BigDecimal card, BigDecimal other) {

    public static final ShiftSales NONE = new ShiftSales(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    public ShiftSales {
        cash = Money.orZero(cash);
        card = Money.orZero(card);
        other = Money.orZero(other);
    }

    /** Un método desconocido no altera los totales. */
    ShiftSales plus(String paymentMethod, BigDecimal amount) {
        String method = paymentMethod != null ? paymentMethod.toUpperCase(Locale.ROOT) : "CASH";
        return switch (method) {
            case "CASH" -> new ShiftSales(Money.of(cash.add(amount)), card, other);
            case "CARD" -> new ShiftSales(cash, Money.of(card.add(amount)), other);
            case "QR", "TRANSFER" -> new ShiftSales(cash, card, Money.of(other.add(amount)));
            default -> this;
        };
    }
}
