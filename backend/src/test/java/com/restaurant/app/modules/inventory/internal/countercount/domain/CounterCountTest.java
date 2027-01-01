package com.restaurant.app.modules.inventory.internal.countercount.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CounterCountTest {

    private static final Instant OPENED = Instant.parse("2026-03-10T12:00:00Z");
    private static final Instant CLOSED = OPENED.plusSeconds(3600);

    private final UUID soda = UUID.randomUUID();
    private final UUID water = UUID.randomUUID();

    @Test
    void expectsWhatWasVerifiedPlusWhatMovedAndKeepsTheOpeningDifferenceApart() {
        CounterCount count = open(Map.of(soda, qty(10)));
        count.verify(Map.of(soda, qty(9)), Map.of(soda, qty(10)), UUID.randomUUID(), OPENED);

        count.saveCount(Map.of(soda, qty(4)), Map.of());
        count.confirm(Map.of(soda, qty(6)), CLOSED); // se vendieron 4

        CounterLine line = count.line(soda);
        assertThat(line.openingDifference()).isEqualByComparingTo("-1");
        assertThat(line.expected()).isEqualByComparingTo("5");
        assertThat(line.difference()).isEqualByComparingTo("-1");
        assertThat(count.productsWithDifference()).isEqualTo(1);
    }

    @Test
    void verifyingAfterSomeSalesDoesNotReportThemAsMissing() {
        CounterCount count = open(Map.of(soda, qty(10)));

        count.verify(Map.of(soda, qty(8)), Map.of(soda, qty(8)), UUID.randomUUID(), OPENED);
        count.saveCount(Map.of(soda, qty(8)), Map.of());
        count.confirm(Map.of(soda, qty(8)), CLOSED);

        assertThat(count.line(soda).openingDifference()).isEqualByComparingTo("0");
        assertThat(count.line(soda).difference()).isEqualByComparingTo("0");
    }

    @Test
    void theCounterIsVerifiedOnlyOnce() {
        CounterCount count = open(Map.of(soda, qty(10)));
        count.verify(Map.of(soda, qty(10)), Map.of(soda, qty(10)), UUID.randomUUID(), OPENED);

        assertThatThrownBy(() ->
            count.verify(Map.of(soda, qty(3)), Map.of(soda, qty(10)), UUID.randomUUID(), OPENED))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void everyProductMustBeCountedBeforeConfirming() {
        CounterCount count = open(Map.of(soda, qty(10), water, qty(5)));
        count.saveCount(Map.of(soda, qty(10)), Map.of());

        assertThatThrownBy(() -> count.confirm(Map.of(soda, qty(10), water, qty(5)), CLOSED))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("1");
        assertThat(count.line(soda).expected()).isNull();
    }

    @Test
    void aZeroNeedsItsReason() {
        CounterCount count = open(Map.of(soda, qty(0).add(qty(2))));
        count.saveCount(Map.of(soda, qty(0)), Map.of(soda, "  "));

        assertThatThrownBy(() -> count.confirm(Map.of(soda, qty(2)), CLOSED))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("0");

        count.saveCount(Map.of(soda, qty(0)), Map.of(soda, "Se rompieron"));
        count.confirm(Map.of(soda, qty(2)), CLOSED);
        assertThat(count.line(soda).difference()).isEqualByComparingTo("-2");
    }

    @Test
    void aSaleThatArrivesAfterTheCountLowersWhatWasExpected() {
        CounterCount count = counted(qty(10), qty(7), qty(10));
        assertThat(count.line(soda).difference()).isEqualByComparingTo("-3");

        count.recordLateSale(soda, qty(3));

        assertThat(count.line(soda).expected()).isEqualByComparingTo("7");
        assertThat(count.line(soda).difference()).isEqualByComparingTo("0");
        assertThat(count.settle()).isEmpty();
    }

    @Test
    void settlingAdjustsOnlyTheDifferenceAndOnlyOnce() {
        CounterCount count = counted(qty(10), qty(8), qty(10));

        assertThat(count.settle()).containsOnlyKeys(soda);
        assertThat(count.line(soda).adjusted()).isEqualByComparingTo("-2");
        assertThat(count.settle()).isEmpty();

        count.returnForCorrection();
        count.saveCount(Map.of(soda, qty(9)), Map.of());
        count.confirm(Map.of(soda, qty(99)), CLOSED.plusSeconds(60)); // no vuelve a calcular lo esperado

        assertThat(count.line(soda).expected()).isEqualByComparingTo("10");
        assertThat(count.settle().get(soda)).isEqualByComparingTo("1");
    }

    @Test
    void anAdjustmentFromAnEarlierShiftIsNotAppliedAgain() {
        // El turno anterior contó 8 con 10 en el sistema y todavía no está consolidado.
        CounterCount count = CounterCount.open(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), OPENED,
            Map.of(soda, qty(10)), Map.of(soda, qty(-2)));
        assertThat(count.line(soda).baseline()).isEqualByComparingTo("8");

        count.absorbAdjustment(soda, qty(-2)); // se consolida el anterior
        count.saveCount(Map.of(soda, qty(7)), Map.of());
        count.confirm(Map.of(soda, qty(8)), CLOSED);

        assertThat(count.line(soda).expected()).isEqualByComparingTo("8");
        assertThat(count.settle().get(soda)).isEqualByComparingTo("-1");
    }

    @Test
    void aLaterCountLeavesNothingToAdjust() {
        CounterCount count = counted(qty(10), qty(8), qty(10));

        count.cover(soda);

        assertThat(count.settle()).isEmpty();
        assertThat(count.line(soda).difference()).isEqualByComparingTo("-2");
    }

    @Test
    void cancellingTheClosingForgetsTheCountButNotTheVerification() {
        CounterCount count = open(Map.of(soda, qty(10)));
        count.verify(Map.of(soda, qty(9)), Map.of(soda, qty(10)), UUID.randomUUID(), OPENED);
        count.saveCount(Map.of(soda, qty(9)), Map.of());

        count.discardClosingCount();

        assertThat(count.line(soda).closingCounted()).isNull();
        assertThat(count.line(soda).openingCounted()).isEqualByComparingTo("9");
    }

    @Test
    void aProductThatArrivesDuringTheShiftIsCountedToo() {
        CounterCount count = open(Map.of(soda, qty(10)));

        count.include(water);
        count.saveCount(Map.of(soda, qty(10), water, qty(6)), Map.of());
        count.confirm(Map.of(soda, qty(10), water, qty(6)), CLOSED);

        assertThat(count.line(water).expected()).isEqualByComparingTo("6");
        assertThat(count.line(water).difference()).isEqualByComparingTo("0");
    }

    @Test
    void rejectsProductsThatAreNotOnTheCounterAndNegativeQuantities() {
        CounterCount count = open(Map.of(soda, qty(10)));

        assertThatThrownBy(() -> count.saveCount(Map.of(water, qty(1)), Map.of()))
            .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> count.saveCount(Map.of(soda, qty(-1)), Map.of()))
            .isInstanceOf(BusinessRuleException.class);
    }

    private CounterCount counted(BigDecimal atOpen, BigDecimal counted, BigDecimal atClose) {
        CounterCount count = open(Map.of(soda, atOpen));
        count.saveCount(Map.of(soda, counted), Map.of());
        count.confirm(Map.of(soda, atClose), CLOSED);
        return count;
    }

    private static CounterCount open(Map<UUID, BigDecimal> stock) {
        return CounterCount.open(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), OPENED, stock, Map.of());
    }

    private static BigDecimal qty(int units) {
        return BigDecimal.valueOf(units);
    }
}
