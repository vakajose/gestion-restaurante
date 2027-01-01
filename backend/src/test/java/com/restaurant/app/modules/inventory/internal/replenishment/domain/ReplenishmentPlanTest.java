package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReplenishmentPlanTest {

    private final UUID counter = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final UUID store = UUID.randomUUID();
    private final UUID cellar = UUID.randomUUID();
    private final UUID water = UUID.randomUUID();
    private final UUID tea = UUID.randomUUID();

    @Test
    @DisplayName("A: se parte del último cierre y no se mueve nada")
    void lastCloseMovesNothing() {
        StockSnapshot stock = snapshot(
            List.of(counter(counter, Map.of(water, qty("2")), Map.of(water, qty("5")))),
            List.of(source(store, Map.of(water, qty("10")))));

        assertThat(InitialStockMode.LAST_CLOSE.plan(stock)).isEmpty();
    }

    @Test
    @DisplayName("B: completa hasta la cantidad configurada, sin sumar a lo que ya hay")
    void replenishCompletesUpToTheTarget() {
        StockSnapshot stock = snapshot(
            List.of(counter(counter, Map.of(water, qty("2")), Map.of(water, qty("5"), tea, qty("5")))),
            List.of(source(store, Map.of(water, qty("10"), tea, qty("2")))));

        List<PlanLine> lines = InitialStockMode.REPLENISH.plan(stock).getFirst().lines();

        PlanLine waterLine = line(lines, water);
        assertThat(waterLine.toMove()).isEqualByComparingTo("3");
        assertThat(waterLine.isShort()).isFalse();
        PlanLine teaLine = line(lines, tea);
        assertThat(teaLine.toMove()).isEqualByComparingTo("2");
        assertThat(teaLine.available()).isEqualByComparingTo("2");
        assertThat(teaLine.isShort()).isTrue();
    }

    @Test
    @DisplayName("B: lo que ya alcanza no se mueve y un saldo negativo se repone completo")
    void replenishHandlesFullAndNegativeBalances() {
        StockSnapshot stock = snapshot(
            List.of(counter(counter, Map.of(water, qty("8"), tea, qty("-2")), Map.of(water, qty("5"), tea, qty("5")))),
            List.of(source(store, Map.of(water, qty("10"), tea, qty("20")))));

        List<PlanLine> lines = InitialStockMode.REPLENISH.plan(stock).getFirst().lines();

        assertThat(line(lines, water).toMove()).isEqualByComparingTo("0");
        assertThat(line(lines, tea).toMove()).isEqualByComparingTo("7");
    }

    @Test
    @DisplayName("B: toma de los almacenes en orden y lo que usa un mostrador ya no está para el siguiente")
    void replenishSharesTheStorageStock() {
        StockSnapshot stock = snapshot(
            List.of(
                counter(counter, Map.of(), Map.of(water, qty("4"))),
                counter(second, Map.of(), Map.of(water, qty("4")))),
            List.of(source(store, Map.of(water, qty("3"))), source(cellar, Map.of(water, qty("3")))));

        List<CounterPlan> plans = InitialStockMode.REPLENISH.plan(stock);

        assertThat(line(plans.get(0).lines(), water).takes())
            .containsExactly(new Take(store, qty("3")), new Take(cellar, qty("1")));
        PlanLine last = line(plans.get(1).lines(), water);
        assertThat(last.toMove()).isEqualByComparingTo("2");
        assertThat(last.isShort()).isTrue();
    }

    @Test
    @DisplayName("B: sin configuración actúa como A")
    void replenishWithoutTargetsMovesNothing() {
        StockSnapshot stock = snapshot(
            List.of(counter(counter, Map.of(water, qty("1")), Map.of())),
            List.of(source(store, Map.of(water, qty("10")))));

        assertThat(InitialStockMode.REPLENISH.plan(stock)).isEmpty();
    }

    @Test
    @DisplayName("C: todo lo almacenado pasa al mostrador de ventas")
    void allStockMovesEverythingToTheSalesCounter() {
        StockSnapshot stock = snapshot(
            List.of(
                counter(counter, Map.of(water, qty("1")), Map.of(water, qty("2"))),
                counter(second, Map.of(), Map.of())),
            List.of(source(store, Map.of(water, qty("3"))), source(cellar, Map.of(water, qty("2"), tea, qty("4")))));

        List<CounterPlan> plans = InitialStockMode.ALL_STOCK.plan(stock);

        assertThat(plans).singleElement().extracting(CounterPlan::counterId).isEqualTo(counter);
        assertThat(line(plans.getFirst().lines(), water).toMove()).isEqualByComparingTo("5");
        assertThat(line(plans.getFirst().lines(), water).target()).isEqualByComparingTo("6");
        assertThat(line(plans.getFirst().lines(), tea).toMove()).isEqualByComparingTo("4");
    }

    @Test
    @DisplayName("La propuesta toma los diez más vendidos con hasta 5 unidades o lo que haya")
    void proposesTheBestSellers() {
        List<ProposalCandidate> candidates = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            candidates.add(new ProposalCandidate(UUID.randomUUID(), "Producto " + (char) ('A' + i), qty(i + ""),
                qty("0"), qty("20")));
        }
        UUID scarce = UUID.randomUUID();
        candidates.add(new ProposalCandidate(scarce, "Escaso", qty("100"), qty("1"), qty("2")));
        candidates.add(new ProposalCandidate(UUID.randomUUID(), "Sin almacén", qty("200"), qty("9"), qty("0")));

        Map<UUID, BigDecimal> proposal = ReplenishmentProposal.of(candidates);

        assertThat(proposal).hasSize(10);
        assertThat(proposal.keySet().iterator().next()).isEqualTo(scarce);
        assertThat(proposal.get(scarce)).isEqualByComparingTo("3");
        assertThat(proposal).doesNotContainKeys(candidates.get(0).itemId(), candidates.get(1).itemId(),
            candidates.get(2).itemId(), candidates.get(13).itemId());
        assertThat(proposal.get(candidates.get(11).itemId())).isEqualByComparingTo("5");
    }

    private static BigDecimal qty(String value) {
        return new BigDecimal(value);
    }

    private static CounterStockLevels counter(UUID id, Map<UUID, BigDecimal> onHand, Map<UUID, BigDecimal> targets) {
        return new CounterStockLevels(id, onHand, targets);
    }

    private static SourceStock source(UUID id, Map<UUID, BigDecimal> available) {
        return new SourceStock(id, available);
    }

    private StockSnapshot snapshot(List<CounterStockLevels> counters, List<SourceStock> sources) {
        return new StockSnapshot(counter, counters, sources);
    }

    private static PlanLine line(List<PlanLine> lines, UUID item) {
        return lines.stream().filter(line -> line.itemId().equals(item)).findFirst().orElseThrow();
    }
}
