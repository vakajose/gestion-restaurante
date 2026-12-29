package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.RotationPolicy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

interface LotAllocationStrategy {

    boolean supports(RotationPolicy policy);

    LotAllocationResult allocate(LotAllocationContext context);

    record LotAllocationContext(
        InventoryItem item,
        List<InventoryLot> activeLots,
        BigDecimal quantity,
        LocalDate branchToday,
        ExpiredLotPolicy expiredLotPolicy,
        boolean allowNegative,
        boolean allowExpiredExplicitly
    ) {
        public LotAllocationContext {
            activeLots = activeLots != null ? List.copyOf(activeLots) : List.of();
        }
    }

    record LotSlice(
        UUID lotId,
        String lotCode,
        BigDecimal quantity,
        BigDecimal lotUnitCost,
        boolean deficitSlice,
        boolean expiredSlice
    ) {
    }

    record LotAllocationResult(
        List<LotSlice> slices,
        List<String> warnings
    ) {
        public LotAllocationResult {
            slices = slices != null ? List.copyOf(slices) : List.of();
            warnings = warnings != null ? List.copyOf(warnings) : List.of();
        }
    }
}
