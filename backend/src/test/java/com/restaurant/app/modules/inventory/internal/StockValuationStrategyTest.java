package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StockValuationStrategyTest {

    private final WeightedAverageValuationStrategy wac = new WeightedAverageValuationStrategy();
    private final LotActualCostValuationStrategy lotActual = new LotActualCostValuationStrategy();

    @Test
    @DisplayName("WEIGHTED_AVERAGE protege saldo previo negativo con max(prevQty, 0) y reduce WAC ante bonificación a costo 0")
    void wacProtectsNegativePriorBalanceAndHandlesZeroCostBonus() {
        // 1. Saldo previo negativo (-5) con costo previo 10.00, entran 10 unidades a 20.00 -> WAC = 20.0000
        StockValuationStrategy.InboundValuationResult afterNegative = wac.valueInbound(
            new BigDecimal("-5.0000"),
            new BigDecimal("10.0000"),
            new BigDecimal("10.0000"),
            new BigDecimal("20.0000"),
            new BigDecimal("200.0000"),
            List.of()
        );
        assertThat(afterNegative.newAverageUnitCost()).isEqualByComparingTo("20.0000");

        // 2. Saldo previo 10 a WAC 10.00 + bonificación de 10 a costo 0 -> WAC = 5.0000
        StockValuationStrategy.InboundValuationResult afterBonus = wac.valueInbound(
            new BigDecimal("10.0000"),
            new BigDecimal("10.0000"),
            new BigDecimal("10.0000"),
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            List.of()
        );
        assertThat(afterBonus.newAverageUnitCost()).isEqualByComparingTo("5.0000");
    }

    @Test
    @DisplayName("WEIGHTED_AVERAGE valoriza salidas al WAC actual sin alterar el costo promedio ni los costos de lote")
    void wacValuesOutboundSlicesAtAverageCost() {
        UUID lot1 = UUID.randomUUID();
        UUID lot2 = UUID.randomUUID();
        List<LotAllocationStrategy.LotSlice> slices = List.of(
            new LotAllocationStrategy.LotSlice(lot1, "L1", new BigDecimal("3.0000"), new BigDecimal("8.0000"), false, false),
            new LotAllocationStrategy.LotSlice(lot2, "L2", new BigDecimal("2.0000"), new BigDecimal("12.0000"), false, false)
        );

        StockValuationStrategy.OutboundValuationResult out = wac.valueOutbound(
            new BigDecimal("10.5000"),
            slices,
            List.of()
        );

        assertThat(out.newAverageUnitCost()).isEqualByComparingTo("10.5000");
        assertThat(out.valuedSlices()).hasSize(2);
        assertThat(out.valuedSlices().get(0).unitCost()).isEqualByComparingTo("10.5000");
        assertThat(out.valuedSlices().get(0).totalCost()).isEqualByComparingTo("31.50");
        assertThat(out.valuedSlices().get(1).unitCost()).isEqualByComparingTo("10.5000");
        assertThat(out.valuedSlices().get(1).totalCost()).isEqualByComparingTo("21.00");
    }

    @Test
    @DisplayName("LOT_ACTUAL_COST valoriza cada slice al costo exacto del lote y recalcula promedio de lotes remanentes")
    void lotActualCostPricesEachSliceAtLotCostAndUpdatesRemainingAverage() {
        UUID lot1Id = UUID.randomUUID();
        UUID lot2Id = UUID.randomUUID();
        List<LotAllocationStrategy.LotSlice> slices = List.of(
            new LotAllocationStrategy.LotSlice(lot1Id, "L1", new BigDecimal("4.0000"), new BigDecimal("8.0000"), false, false),
            new LotAllocationStrategy.LotSlice(lot2Id, "L2", new BigDecimal("2.0000"), new BigDecimal("15.0000"), false, false)
        );

        // Quedan 4 unidades de L2 (a 15.00) y 6 unidades de L3 (a 20.00) -> promedio remanente = (60 + 120) / 10 = 18.0000
        InventoryLot rem2 = new InventoryLot(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "L2",
            LocalDate.now(), null, new BigDecimal("15.0000"), new BigDecimal("6.0000"), new BigDecimal("4.0000"),
            InventoryLotStatus.ACTIVE, null
        );
        InventoryLot rem3 = new InventoryLot(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "L3",
            LocalDate.now(), null, new BigDecimal("20.0000"), new BigDecimal("6.0000"), new BigDecimal("6.0000"),
            InventoryLotStatus.ACTIVE, null
        );

        StockValuationStrategy.OutboundValuationResult out = lotActual.valueOutbound(
            new BigDecimal("11.0000"),
            slices,
            List.of(rem2, rem3)
        );

        assertThat(out.valuedSlices().get(0).unitCost()).isEqualByComparingTo("8.0000");
        assertThat(out.valuedSlices().get(0).totalCost()).isEqualByComparingTo("32.00");
        assertThat(out.valuedSlices().get(1).unitCost()).isEqualByComparingTo("15.0000");
        assertThat(out.valuedSlices().get(1).totalCost()).isEqualByComparingTo("30.00");
        assertThat(out.newAverageUnitCost()).isEqualByComparingTo("18.0000");
    }
}
