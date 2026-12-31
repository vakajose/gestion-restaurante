package com.restaurant.app.modules.finance.internal.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/** Ventas pagadas del turno según sus órdenes, para la revisión. */
public record AuditedSales(BigDecimal cash, BigDecimal card, BigDecimal qr, BigDecimal transfer) {

    /** Un método sin pagos toma el total acumulado en el turno; QR y transferencia lo comparten. */
    public static AuditedSales of(List<MethodAmount> paid, ShiftSales recorded) {
        BigDecimal cash = BigDecimal.ZERO;
        BigDecimal card = BigDecimal.ZERO;
        BigDecimal qr = BigDecimal.ZERO;
        BigDecimal transfer = BigDecimal.ZERO;
        for (MethodAmount payment : paid) {
            String method = payment.method() != null ? payment.method().toUpperCase(Locale.ROOT) : "CASH";
            BigDecimal amount = Money.orZero(payment.amount());
            switch (method) {
                case "CARD" -> card = card.add(amount);
                case "QR" -> qr = qr.add(amount);
                case "TRANSFER" -> transfer = transfer.add(amount);
                default -> cash = cash.add(amount);
            }
        }
        return new AuditedSales(
            orRecorded(cash, recorded.cash()),
            orRecorded(card, recorded.card()),
            transfer.signum() == 0 ? orRecorded(qr, recorded.other()) : qr,
            transfer
        );
    }

    private static BigDecimal orRecorded(BigDecimal audited, BigDecimal recorded) {
        return audited.signum() == 0 && recorded.signum() > 0 ? recorded : audited;
    }
}
