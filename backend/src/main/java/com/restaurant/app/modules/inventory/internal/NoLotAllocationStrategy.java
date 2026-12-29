package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.RotationPolicy;
import org.springframework.stereotype.Component;

import java.math.RoundingMode;
import java.util.List;

@Component
class NoLotAllocationStrategy implements LotAllocationStrategy {

    @Override
    public boolean supports(RotationPolicy policy) {
        return policy == RotationPolicy.NONE || policy == null;
    }

    @Override
    public LotAllocationResult allocate(LotAllocationContext context) {
        return new LotAllocationResult(
            List.of(new LotSlice(
                null,
                null,
                context.quantity().setScale(4, RoundingMode.HALF_UP),
                null,
                false,
                false
            )),
            List.of()
        );
    }
}
