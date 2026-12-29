package com.restaurant.app.modules.inventory.internal;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Component
class LotActualCostValuationStrategy implements StockValuationStrategy {

    private final WeightedAverageValuationStrategy wacFallback = new WeightedAverageValuationStrategy();

    @Override
    public boolean supports(ValuationMethod method) {
        return method == ValuationMethod.LOT_ACTUAL_COST;
    }

    @Override
    public InboundValuationResult valueInbound(
        BigDecimal prevBranchQty,
        BigDecimal prevAvgCost,
        BigDecimal inboundQty,
        BigDecimal resolvedUnitCost,
        BigDecimal exactInboundValue,
        List<InventoryLot> activeLotsAfterInbound
    ) {
        BigDecimal lotsWeighted = computeActiveLotsWeightedAverage(activeLotsAfterInbound);
        if (lotsWeighted != null) {
            return new InboundValuationResult(lotsWeighted);
        }
        return wacFallback.valueInbound(
            prevBranchQty, prevAvgCost, inboundQty, resolvedUnitCost, exactInboundValue, activeLotsAfterInbound
        );
    }

    @Override
    public OutboundValuationResult valueOutbound(
        BigDecimal prevAvgCost,
        List<LotAllocationStrategy.LotSlice> slices,
        List<InventoryLot> activeLotsAfterOutbound
    ) {
        BigDecimal fallbackCost = prevAvgCost != null ? prevAvgCost.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        List<ValuedSlice> valued = new ArrayList<>(slices.size());
        for (LotAllocationStrategy.LotSlice slice : slices) {
            BigDecimal qty = slice.quantity().setScale(4, RoundingMode.HALF_UP);
            BigDecimal unitCost = slice.lotUnitCost() != null
                ? slice.lotUnitCost().setScale(4, RoundingMode.HALF_UP)
                : fallbackCost;
            BigDecimal totalCost = unitCost.multiply(qty).setScale(2, RoundingMode.HALF_UP);
            valued.add(new ValuedSlice(
                slice.lotId(),
                slice.lotCode(),
                qty,
                unitCost,
                totalCost,
                slice.deficitSlice(),
                slice.expiredSlice()
            ));
        }

        BigDecimal remainingAvg = computeActiveLotsWeightedAverage(activeLotsAfterOutbound);
        BigDecimal newAvgCost = remainingAvg != null ? remainingAvg : fallbackCost;
        return new OutboundValuationResult(valued, newAvgCost);
    }

    private BigDecimal computeActiveLotsWeightedAverage(List<InventoryLot> lots) {
        if (lots == null || lots.isEmpty()) {
            return null;
        }
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalValue = BigDecimal.ZERO;
        for (InventoryLot lot : lots) {
            if (lot.getCurrentQuantity() == null || lot.getCurrentQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal qty = lot.getCurrentQuantity();
            BigDecimal cost = lot.getUnitCost() != null ? lot.getUnitCost() : BigDecimal.ZERO;
            totalQty = totalQty.add(qty);
            totalValue = totalValue.add(qty.multiply(cost));
        }
        if (totalQty.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return totalValue.divide(totalQty, 4, RoundingMode.HALF_UP);
    }
}
