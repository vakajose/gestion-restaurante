package com.restaurant.app.modules.finance.internal.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SalesByMethodTest {

    private static final ShiftSales RECORDED =
        new ShiftSales(new BigDecimal("10"), new BigDecimal("20"), new BigDecimal("30"));

    private static MethodAmount row(String method, String amount) {
        return new MethodAmount(method, new BigDecimal(amount));
    }

    @Test
    @DisplayName("Con pagos registrados, el desglose sale de los pagos")
    void usesPaymentsWhenPresent() {
        Map<String, BigDecimal> result = SalesByMethod.of(List.of(row("qr", "5"), row("CASH", "2.5")), RECORDED).asMap();

        assertThat(result).containsExactlyInAnyOrderEntriesOf(Map.of(
            "CASH", new BigDecimal("2.50"), "QR", new BigDecimal("5.00"),
            "CARD", new BigDecimal("0.00"), "TRANSFER", new BigDecimal("0.00")
        ));
    }

    @Test
    @DisplayName("Sin pagos registrados, usa los totales acumulados en el turno")
    void fallsBackToRecordedTotals() {
        Map<String, BigDecimal> result = SalesByMethod.of(List.of(row("CASH", "0")), RECORDED).asMap();

        assertThat(result).containsExactlyInAnyOrderEntriesOf(Map.of(
            "CASH", new BigDecimal("10.00"), "CARD", new BigDecimal("20.00"),
            "QR", new BigDecimal("30.00"), "TRANSFER", new BigDecimal("0.00")
        ));
    }

    @Test
    @DisplayName("Suma desgloses de varios turnos")
    void addsBreakdowns() {
        SalesByMethod total = SalesByMethod.empty()
            .plus(Map.of("CASH", new BigDecimal("1")))
            .plus(Map.of("cash", new BigDecimal("2"), "QR", new BigDecimal("4")));

        assertThat(total.asMap().get("CASH")).isEqualByComparingTo("3");
        assertThat(total.asMap().get("QR")).isEqualByComparingTo("4");
    }

    @Test
    @DisplayName("La revisión suma por método y completa con el turno los métodos sin pagos")
    void auditsPaidOrders() {
        AuditedSales audited = AuditedSales.of(
            List.of(row("CASH", "1"), row("BONO", "2"), row("TRANSFER", "4")), RECORDED
        );

        assertThat(audited.cash()).isEqualByComparingTo("3");
        assertThat(audited.card()).isEqualByComparingTo("20");
        assertThat(audited.qr()).isEqualByComparingTo("0");
        assertThat(audited.transfer()).isEqualByComparingTo("4");
        assertThat(AuditedSales.of(List.of(), RECORDED).qr()).isEqualByComparingTo("30");
    }
}
