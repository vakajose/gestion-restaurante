package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CashShiftTest {

    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(600);
    private final ShiftActor cashier = new ShiftActor(UUID.randomUUID(), false);
    private final ShiftActor otherCashier = new ShiftActor(UUID.randomUUID(), false);
    private final ShiftActor supervisor = new ShiftActor(UUID.randomUUID(), true);

    private CashShift open(SharingMode mode, String initialCash) {
        return CashShift.open(UUID.randomUUID(), UUID.randomUUID(), cashier.userId(), mode, amount(initialCash), NOW);
    }

    private CashShift openWith(String initialCash) {
        return open(SharingMode.SHARED, initialCash);
    }

    private CashShift inReview(String initialCash, String counted) {
        CashShift shift = openWith(initialCash);
        shift.startClosing(cashier, NOW);
        shift.confirmCount(cashier, amount(counted), null, BigDecimal.ZERO, NOW);
        return shift;
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    private static void assertEvents(CashShift shift, ShiftEventType... types) {
        assertThat(shift.newEvents()).extracting(ShiftEvent::type).containsExactly(types);
    }

    @Test
    @DisplayName("Al confirmar, el efectivo esperado es fondo + ventas en efectivo - gastos - devoluciones")
    void confirmsCountWithExpectedCashAndDifference() {
        CashShift shift = openWith("200");
        shift.recordSale(cashier.userId(), "CASH", amount("70"), NOW);
        shift.recordSale(cashier.userId(), "CARD", amount("500"), NOW);
        shift.recordRefund(amount("10"));

        shift.startClosing(cashier, NOW);
        shift.confirmCount(cashier, amount("238"), " Faltan 2 ", amount("20"), LATER);

        assertThat(shift.status()).isEqualTo(ShiftStatus.IN_REVIEW);
        assertThat(shift.cashCount().expected()).isEqualByComparingTo("240.00");
        assertThat(shift.cashCount().actual()).isEqualByComparingTo("238.00");
        assertThat(shift.cashCount().difference()).isEqualByComparingTo("-2.00");
        assertThat(shift.cashExpenses()).isEqualByComparingTo("20.00");
        assertThat(shift.closedBy()).isEqualTo(cashier.userId());
        assertThat(shift.closedAt()).isEqualTo(LATER);
        assertThat(shift.reconciliation())
            .isEqualTo(new Reconciliation(ReconciliationStatus.CONFIRMED, "Faltan 2", null));
        assertEvents(shift, ShiftEventType.OPENED, ShiftEventType.CLOSING_STARTED, ShiftEventType.COUNT_CONFIRMED);
    }

    @Test
    @DisplayName("Confirmar exige haber iniciado el cierre y contar un importe")
    void confirmRequiresClosingAndAnAmount() {
        CashShift shift = openWith("50");

        assertThatThrownBy(() -> shift.confirmCount(cashier, BigDecimal.TEN, null, BigDecimal.ZERO, NOW))
            .isInstanceOf(BusinessRuleException.class);
        shift.startClosing(cashier, NOW);
        assertThatThrownBy(() -> shift.confirmCount(cashier, null, null, BigDecimal.ZERO, NOW))
            .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> shift.confirmCount(cashier, amount("-1"), null, BigDecimal.ZERO, NOW))
            .isInstanceOf(ValidationException.class);
        assertThat(shift.status()).isEqualTo(ShiftStatus.CLOSING);
    }

    @Test
    @DisplayName("En cierre guarda el avance sin revelar lo esperado, y al cancelar lo descarta")
    void savesDraftBlindAndDiscardsItOnCancel() {
        CashShift shift = openWith("50");
        shift.startClosing(cashier, NOW);

        shift.saveCount(cashier, amount("45"), "Falta contar monedas");

        assertThat(shift.cashCount().actual()).isEqualByComparingTo("45");
        assertThat(shift.cashCount().expected()).isNull();
        assertThat(shift.cashCount().difference()).isNull();
        assertThat(shift.reconciliation().cashierNotes()).isEqualTo("Falta contar monedas");

        shift.cancelClosing(cashier, null, NOW);

        assertThat(shift.status()).isEqualTo(ShiftStatus.OPEN);
        assertThat(shift.closedBy()).isNull();
        assertThat(shift.cashCount()).isEqualTo(CashCount.PENDING);
        assertThat(shift.reconciliation()).isEqualTo(Reconciliation.PENDING);
    }

    @Test
    @DisplayName("El cierre que inició otra persona solo lo libera un supervisor, con motivo")
    void onlySupervisorReleasesSomeoneElsesClosing() {
        CashShift shift = openWith("0");
        shift.startClosing(cashier, NOW);

        assertThatThrownBy(() -> shift.cancelClosing(otherCashier, "Quiero vender", NOW))
            .isInstanceOf(UnauthorizedOperationException.class);
        assertThatThrownBy(() -> shift.cancelClosing(supervisor, " ", NOW)).isInstanceOf(ValidationException.class);

        shift.cancelClosing(supervisor, "El cajero se retiró", LATER);

        assertThat(shift.status()).isEqualTo(ShiftStatus.OPEN);
        assertThat(shift.newEvents().getLast()).isEqualTo(new ShiftEvent(
            ShiftEventType.CLOSING_CANCELLED, supervisor.userId(), "El cajero se retiró", LATER
        ));
    }

    @Test
    @DisplayName("Un turno propio solo lo cierra su dueño o un supervisor; uno común, cualquiera del puesto")
    void ownShiftIsClosedByItsOwner() {
        CashShift own = open(SharingMode.INDIVIDUAL, "0");
        assertThatThrownBy(() -> own.startClosing(otherCashier, NOW))
            .isInstanceOf(UnauthorizedOperationException.class);
        assertThat(own.isOpen()).isTrue();
        own.startClosing(supervisor, NOW);
        assertThat(own.closedBy()).isEqualTo(supervisor.userId());
        assertThat(own.newEvents().getLast().actorId()).isEqualTo(supervisor.userId());

        CashShift shared = openWith("0");
        shared.startClosing(otherCashier, NOW);
        assertThat(shared.status()).isEqualTo(ShiftStatus.CLOSING);
    }

    @Test
    @DisplayName("Solo se vende en un turno abierto y, si es propio, solo su dueño")
    void acceptsLiveSalesOnlyWhenOpenAndAllowed() {
        CashShift own = open(SharingMode.INDIVIDUAL, "0");
        assertThat(own.acceptsSalesFrom(cashier.userId())).isTrue();
        assertThat(own.acceptsSalesFrom(otherCashier.userId())).isFalse();
        own.startClosing(cashier, NOW);
        assertThat(own.acceptsSalesFrom(cashier.userId())).isFalse();

        assertThat(openWith("0").acceptsSalesFrom(otherCashier.userId())).isTrue();
    }

    @Test
    @DisplayName("Cada método de pago suma en su total")
    void recordsSalesByMethod() {
        CashShift shift = openWith("0");

        shift.recordSale(null, null, amount("1"), NOW);
        shift.recordSale(null, "cash", amount("2"), NOW);
        shift.recordSale(null, "CARD", amount("4"), NOW);
        shift.recordSale(null, "QR", amount("8"), NOW);
        shift.recordSale(null, "TRANSFER", amount("16"), NOW);
        shift.recordSale(null, "MIXED", amount("32"), NOW);

        assertThat(shift.sales().cash()).isEqualByComparingTo("3");
        assertThat(shift.sales().card()).isEqualByComparingTo("4");
        assertThat(shift.sales().other()).isEqualByComparingTo("24");
        assertEvents(shift, ShiftEventType.OPENED);
    }

    @Test
    @DisplayName("Una venta tardía recalcula un turno en revisión y lo avisa")
    void lateSaleRecalculatesShiftInReview() {
        CashShift shift = inReview("100", "130");

        shift.recordSale(otherCashier.userId(), "CASH", amount("30"), LATER);

        assertThat(shift.cashCount().expected()).isEqualByComparingTo("130.00");
        assertThat(shift.cashCount().difference()).isEqualByComparingTo("0.00");
        ShiftEvent notice = shift.newEvents().getLast();
        assertThat(notice.type()).isEqualTo(ShiftEventType.LATE_SALE);
        assertThat(notice.reason()).contains("30.00").contains("CASH");
    }

    @Test
    @DisplayName("Una venta tardía no modifica un turno consolidado: queda como incidencia")
    void lateSaleOnConsolidatedShiftIsOnlyAnIncident() {
        CashShift shift = inReview("100", "100");
        shift.consolidate(supervisor.userId(), null, NOW);

        shift.recordSale(cashier.userId(), "CASH", amount("30"), LATER);

        assertThat(shift.sales().cash()).isEqualByComparingTo("0");
        assertThat(shift.cashCount().difference()).isEqualByComparingTo("0.00");
        assertThat(shift.newEvents().getLast().type()).isEqualTo(ShiftEventType.LATE_SALE);
    }

    @Test
    @DisplayName("Durante el cierre no se registran devoluciones")
    void closingRejectsRefunds() {
        CashShift shift = openWith("100");
        shift.startClosing(cashier, NOW);

        assertThatThrownBy(() -> shift.recordRefund(BigDecimal.TEN)).isInstanceOf(BusinessRuleException.class);
        assertThat(shift.cashRefunds()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Un turno devuelto se corrige y vuelve a revisión, conservando su hora de cierre")
    void returnedShiftIsCorrectedAndReviewedAgain() {
        CashShift shift = inReview("100", "90");
        assertThatThrownBy(() -> shift.returnToCashier(supervisor.userId(), null, NOW))
            .isInstanceOf(ValidationException.class);

        shift.returnToCashier(supervisor.userId(), "Revisa los billetes de 10", NOW);
        assertThat(shift.status()).isEqualTo(ShiftStatus.RETURNED);
        assertThat(shift.reconciliation().status()).isEqualTo(ReconciliationStatus.RETURNED);
        assertThat(shift.reconciliation().returnReason()).isEqualTo("Revisa los billetes de 10");
        assertThatThrownBy(() -> shift.consolidate(supervisor.userId(), "ok", NOW))
            .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> shift.confirmCount(otherCashier, amount("100"), null, BigDecimal.ZERO, LATER))
            .isInstanceOf(UnauthorizedOperationException.class);

        shift.confirmCount(cashier, amount("100"), "Apareció un billete", BigDecimal.ZERO, LATER);

        assertThat(shift.status()).isEqualTo(ShiftStatus.IN_REVIEW);
        assertThat(shift.cashCount().difference()).isEqualByComparingTo("0.00");
        assertThat(shift.closedAt()).isEqualTo(NOW);
        assertThat(shift.reconciliation().returnReason()).isNull();
    }

    @Test
    @DisplayName("Consolidar con diferencia exige una nota; sin diferencia es opcional")
    void consolidationWithDifferenceRequiresNote() {
        CashShift withDifference = inReview("100", "90");
        assertThatThrownBy(() -> withDifference.consolidate(supervisor.userId(), " ", NOW))
            .isInstanceOf(ValidationException.class);
        withDifference.consolidate(supervisor.userId(), "Se descuenta al cajero", NOW);
        assertThat(withDifference.status()).isEqualTo(ShiftStatus.CONSOLIDATED);

        CashShift balanced = inReview("100", "100");
        balanced.consolidate(supervisor.userId(), null, NOW);
        assertThat(balanced.consolidation()).isEqualTo(new Consolidation(supervisor.userId(), NOW, null));
    }

    @Test
    @DisplayName("Solo se reabre un turno consolidado, con motivo, y vuelve a revisión")
    void reopensOnlyConsolidatedShiftWithReason() {
        CashShift shift = inReview("0", "0");
        assertThatThrownBy(() -> shift.reopenForReview(supervisor.userId(), "Error", NOW))
            .isInstanceOf(BusinessRuleException.class);

        shift.consolidate(supervisor.userId(), "Revisado", NOW);
        assertThatThrownBy(() -> shift.reopenForReview(supervisor.userId(), "", NOW))
            .isInstanceOf(ValidationException.class);
        shift.reopenForReview(supervisor.userId(), "Faltó un gasto", NOW);

        assertThat(shift.status()).isEqualTo(ShiftStatus.IN_REVIEW);
        assertThat(shift.consolidation()).isEqualTo(new Consolidation(null, null, "Revisado"));
        assertThat(shift.newEvents().getLast().reason()).isEqualTo("Faltó un gasto");
    }

    @Test
    @DisplayName("Lo operaron quien lo abrió, quien vendió y quien lo cerró")
    void knowsWhoOperatedIt() {
        CashShift shift = openWith("0");
        shift.recordSale(otherCashier.userId(), "CASH", BigDecimal.TEN, NOW);
        shift.startClosing(supervisor, NOW);

        assertThat(shift.wasOperatedBy(cashier.userId())).isTrue();
        assertThat(shift.wasOperatedBy(otherCashier.userId())).isTrue();
        assertThat(shift.wasOperatedBy(supervisor.userId())).isTrue();
        assertThat(shift.wasOperatedBy(UUID.randomUUID())).isFalse();
    }

    private CashShift closingWithCounter() {
        CashShift shift = openWith("100");
        shift.includeCounter();
        shift.startClosing(cashier, NOW);
        return shift;
    }

    private CashShift inReviewWithCounter() {
        CashShift shift = closingWithCounter();
        shift.confirmCount(cashier, amount("100"), "caja", "mostrador", BigDecimal.ZERO, NOW);
        return shift;
    }

    @Test
    @DisplayName("Confirmar cierra los dos cuadres, cada uno con su nota")
    void confirmsBothReconciliations() {
        CashShift shift = inReviewWithCounter();

        assertThat(shift.reconciliation())
            .isEqualTo(new Reconciliation(ReconciliationStatus.CONFIRMED, "caja", null));
        assertThat(shift.counterReconciliation())
            .isEqualTo(new Reconciliation(ReconciliationStatus.CONFIRMED, "mostrador", null));
    }

    @Test
    @DisplayName("Sin mostrador no hay segundo cuadre ni se puede devolver")
    void shiftWithoutCounterHasOnlyCash() {
        CashShift shift = inReview("100", "100");

        assertThat(shift.counterReconciliation()).isNull();
        assertThatThrownBy(() ->
            shift.returnToCashier(supervisor.userId(), ReconciliationKind.COUNTER, "Revisa", NOW))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("Al devolver el mostrador, la caja queda bloqueada y corregir exige explicar el motivo")
    void returnedCounterLocksTheCashCount() {
        CashShift shift = inReviewWithCounter();
        shift.returnToCashier(supervisor.userId(), ReconciliationKind.COUNTER, "Faltan aguas", NOW);

        assertThat(shift.status()).isEqualTo(ShiftStatus.RETURNED);
        assertThat(shift.needsCounterCount()).isTrue();
        assertThatThrownBy(() ->
            shift.confirmCount(cashier, amount("100"), null, " ", BigDecimal.ZERO, LATER))
            .isInstanceOf(ValidationException.class);

        shift.confirmCount(cashier, amount("1"), "otra", "Anoté mal", BigDecimal.ZERO, LATER);

        assertThat(shift.status()).isEqualTo(ShiftStatus.IN_REVIEW);
        assertThat(shift.cashCount().actual()).isEqualByComparingTo("100");
        assertThat(shift.reconciliation().cashierNotes()).isEqualTo("caja");
        assertThat(shift.counterReconciliation().cashierNotes()).isEqualTo("Anoté mal");
    }

    @Test
    @DisplayName("Al devolver la caja, el mostrador no se vuelve a contar; se pueden devolver los dos")
    void eachReconciliationIsReturnedOnItsOwn() {
        CashShift shift = inReviewWithCounter();
        shift.returnToCashier(supervisor.userId(), ReconciliationKind.CASH, "Recuenta", NOW);
        assertThat(shift.needsCounterCount()).isFalse();
        assertThat(shift.counterReconciliation().status()).isEqualTo(ReconciliationStatus.CONFIRMED);

        shift.returnToCashier(supervisor.userId(), ReconciliationKind.COUNTER, "Y el mostrador", NOW);
        assertThat(shift.needsCounterCount()).isTrue();
    }

    @Test
    @DisplayName("Una diferencia en el mostrador exige nota para consolidar, aunque la caja cuadre")
    void counterDifferenceRequiresANote() {
        CashShift shift = inReviewWithCounter();

        assertThat(shift.isBalancedInReview(true)).isFalse();
        assertThat(shift.isBalancedInReview(false)).isTrue();
        assertThatThrownBy(() -> shift.consolidate(supervisor.userId(), null, true, LATER))
            .isInstanceOf(ValidationException.class);
        shift.consolidate(supervisor.userId(), "Revisado", true, LATER);
        assertThat(shift.status()).isEqualTo(ShiftStatus.CONSOLIDATED);
    }

    @Test
    @DisplayName("Cancelar el cierre descarta el avance de los dos cuadres")
    void cancellingResetsBothReconciliations() {
        CashShift shift = closingWithCounter();
        shift.saveCount(cashier, amount("90"), "caja", "mostrador");
        assertThat(shift.counterReconciliation().cashierNotes()).isEqualTo("mostrador");

        shift.cancelClosing(cashier, null, LATER);

        assertThat(shift.counterReconciliation()).isEqualTo(Reconciliation.PENDING);
    }
}
