package com.restaurant.app.modules.inventory.internal;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

interface StockValuationStrategy {

    boolean supports(ValuationMethod method);

    InboundValuationResult valueInbound(
        BigDecimal prevBranchQty,
        BigDecimal prevAvgCost,
        BigDecimal inboundQty,
        BigDecimal resolvedUnitCost,
        BigDecimal exactInboundValue,
        List<InventoryLot> activeLotsAfterInbound
    );

    OutboundValuationResult valueOutbound(
        BigDecimal prevAvgCost,
        List<LotAllocationStrategy.LotSlice> slices,
        List<InventoryLot> activeLotsAfterOutbound
    );

    record InboundValuationResult(BigDecimal newAverageUnitCost) {
    }

    record ValuedSlice(
        UUID lotId,
        String lotCode,
        BigDecimal quantity,
        BigDecimal unitCost,
        BigDecimal totalCost,
        boolean deficitSlice,
        boolean expiredSlice
    ) {
    }

    record OutboundValuationResult(
        List<ValuedSlice> valuedSlices,
        BigDecimal newAverageUnitCost
    ) {
        public OutboundValuationResult {
            valuedSlices = valuedSlices != null ? List.copyOf(valuedSlices) : List.of();
        }
    }
}
