package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CashShiftTest {

    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private final UUID cashier = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();

    private CashShift openWith(String initialCash) {
        return CashShift.open(UUID.randomUUID(), UUID.randomUUID(), cashier, amount(initialCash), NOW);
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    @Test
    @DisplayName("Al cerrar, el efectivo esperado es fondo + ventas en efectivo - gastos - devoluciones")
    void closesWithExpectedCashAndDifference() {
        CashShift shift = openWith("200");
        shift.recordSale("CASH", amount("70"));
        shift.recordSale("CARD", amount("500"));
        shift.recordRefund(amount("10"));

        shift.close(cashier, amount("238"), amount("20"), NOW);

        assertThat(shift.status()).isEqualTo(ShiftStatus.CLOSED);
        assertThat(shift.cashCount().expected()).isEqualByComparingTo("240.00");
        assertThat(shift.cashCount().actual()).isEqualByComparingTo("238.00");
        assertThat(shift.cashCount().difference()).isEqualByComparingTo("-2.00");
        assertThat(shift.cashExpenses()).isEqualByComparingTo("20.00");
        assertThat(shift.closedBy()).isEqualTo(cashier);
        assertThat(shift.closedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("Sin importe contado se asume cero")
    void closesWithZeroWhenNothingWasCounted() {
        CashShift shift = openWith("50");

        shift.close(cashier, null, BigDecimal.ZERO, NOW);

        assertThat(shift.cashCount().difference()).isEqualByComparingTo("-50.00");
    }

    @Test
    @DisplayName("Cada método de pago suma en su total")
    void recordsSalesByMethod() {
        CashShift shift = openWith("0");

        shift.recordSale(null, amount("1"));
        shift.recordSale("cash", amount("2"));
        shift.recordSale("CARD", amount("4"));
        shift.recordSale("QR", amount("8"));
        shift.recordSale("TRANSFER", amount("16"));
        shift.recordSale("MIXED", amount("32"));

        assertThat(shift.sales().cash()).isEqualByComparingTo("3");
        assertThat(shift.sales().card()).isEqualByComparingTo("4");
        assertThat(shift.sales().other()).isEqualByComparingTo("24");
    }

    @Test
    @DisplayName("Un turno cerrado no recibe ventas ni se cierra otra vez")
    void closedShiftRejectsSalesAndSecondClose() {
        CashShift shift = openWith("0");
        shift.close(cashier, BigDecimal.ZERO, BigDecimal.ZERO, NOW);

        shift.recordSale("CASH", amount("5"));

        assertThat(shift.sales().cash()).isEqualByComparingTo("0");
        assertThatThrownBy(() -> shift.close(cashier, BigDecimal.ZERO, BigDecimal.ZERO, NOW))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessage("El turno de caja ya se encuentra cerrado");
    }

    @Test
    @DisplayName("Solo se consolida un turno cerrado y solo se reabre uno consolidado")
    void consolidatesAndReopensOnlyFromTheRightState() {
        CashShift shift = openWith("0");
        assertThatThrownBy(() -> shift.consolidate(admin, "ok", NOW))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessage("Solo se pueden consolidar turnos en estado CERRADO");

        shift.close(cashier, BigDecimal.ZERO, BigDecimal.ZERO, NOW);
        assertThatThrownBy(shift::reopenToClosed)
            .isInstanceOf(BusinessRuleException.class)
            .hasMessage("Solo se pueden reabrir turnos en estado CONSOLIDADO");

        shift.consolidate(admin, "Revisado", NOW);
        assertThat(shift.status()).isEqualTo(ShiftStatus.CONSOLIDATED);
        assertThat(shift.consolidation()).isEqualTo(new Consolidation(admin, NOW, "Revisado"));

        shift.reopenToClosed();
        assertThat(shift.status()).isEqualTo(ShiftStatus.CLOSED);
        assertThat(shift.consolidation()).isEqualTo(new Consolidation(null, null, "Revisado"));
    }

    @Test
    @DisplayName("Lo operaron quien lo abrió y quien lo cerró")
    void knowsWhoOperatedIt() {
        CashShift shift = openWith("0");
        shift.close(admin, BigDecimal.ZERO, BigDecimal.ZERO, NOW);

        assertThat(shift.wasOperatedBy(cashier)).isTrue();
        assertThat(shift.wasOperatedBy(admin)).isTrue();
        assertThat(shift.wasOperatedBy(UUID.randomUUID())).isFalse();
    }
}
