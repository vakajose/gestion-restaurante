package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.RotationPolicy;
import org.springframework.stereotype.Component;

import java.util.Comparator;

@Component
class FifoLotAllocationStrategy implements LotAllocationStrategy {

    private static final Comparator<InventoryLot> FIFO_COMPARATOR = Comparator
        .comparing(InventoryLot::getReceivedDate, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(InventoryLot::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));

    @Override
    public boolean supports(RotationPolicy policy) {
        return policy == RotationPolicy.FIFO;
    }

    @Override
    public LotAllocationResult allocate(LotAllocationContext context) {
        return FefoLotAllocationStrategy.allocateOrdered(context, FIFO_COMPARATOR);
    }
}
