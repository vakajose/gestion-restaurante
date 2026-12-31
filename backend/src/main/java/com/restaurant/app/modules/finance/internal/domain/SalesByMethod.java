package com.restaurant.app.modules.finance.internal.domain;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Ventas por método de pago, con los cuatro métodos siempre presentes. */
public final class SalesByMethod {

    private final Map<String, BigDecimal> amounts;

    private SalesByMethod(Map<String, BigDecimal> amounts) {
        this.amounts = amounts;
    }

    public static SalesByMethod empty() {
        Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        List.of("CASH", "QR", "CARD", "TRANSFER").forEach(method -> amounts.put(method, Money.ZERO));
        return new SalesByMethod(amounts);
    }

    /** Usa los pagos registrados; los turnos sin ese detalle conservan sus totales acumulados. */
    public static SalesByMethod of(List<MethodAmount> payments, ShiftSales recorded) {
        SalesByMethod result = empty();
        List<MethodAmount> valid = payments.stream()
            .filter(payment -> payment.method() != null && payment.amount() != null && payment.amount().signum() > 0)
            .toList();
        if (valid.isEmpty()) {
            result.amounts.put("CASH", Money.of(recorded.cash()));
            result.amounts.put("CARD", Money.of(recorded.card()));
            result.amounts.put("QR", Money.of(recorded.other()));
        }
        valid.forEach(payment -> result.add(payment.method(), payment.amount()));
        return result;
    }

    public SalesByMethod plus(Map<String, BigDecimal> other) {
        SalesByMethod result = new SalesByMethod(new LinkedHashMap<>(amounts));
        other.forEach(result::add);
        return result;
    }

    private void add(String method, BigDecimal amount) {
        amounts.merge(method.toUpperCase(Locale.ROOT), Money.of(amount), BigDecimal::add);
    }

    public Map<String, BigDecimal> asMap() {
        return Map.copyOf(amounts);
    }
}
