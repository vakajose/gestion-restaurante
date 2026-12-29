package com.restaurant.app.modules.inventory.internal;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Component
class WeightedAverageValuationStrategy implements StockValuationStrategy {

    @Override
    public boolean supports(ValuationMethod method) {
        return method == ValuationMethod.WEIGHTED_AVERAGE || method == null;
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
        BigDecimal safePrevQty = prevBranchQty != null ? prevBranchQty : BigDecimal.ZERO;
        BigDecimal safePrevCost = prevAvgCost != null ? prevAvgCost : BigDecimal.ZERO;
        BigDecimal safeInboundCost = resolvedUnitCost != null ? resolvedUnitCost.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal safeExactValue = exactInboundValue != null
            ? exactInboundValue
            : safeInboundCost.multiply(inboundQty);

        BigDecimal effectivePrevQty = safePrevQty.max(BigDecimal.ZERO);
        BigDecimal denominator = effectivePrevQty.add(inboundQty);

        BigDecimal newAvgCost;
        if (denominator.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal prevValue = effectivePrevQty.multiply(safePrevCost);
            newAvgCost = prevValue.add(safeExactValue).divide(denominator, 4, RoundingMode.HALF_UP);
        } else {
            newAvgCost = safeInboundCost;
        }
        return new InboundValuationResult(newAvgCost);
    }

    @Override
    public OutboundValuationResult valueOutbound(
        BigDecimal prevAvgCost,
        List<LotAllocationStrategy.LotSlice> slices,
        List<InventoryLot> activeLotsAfterOutbound
    ) {
        BigDecimal unitCost = prevAvgCost != null ? prevAvgCost.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        List<ValuedSlice> valued = new ArrayList<>(slices.size());
        for (LotAllocationStrategy.LotSlice slice : slices) {
            BigDecimal qty = slice.quantity().setScale(4, RoundingMode.HALF_UP);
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
        return new OutboundValuationResult(valued, unitCost);
    }
}
