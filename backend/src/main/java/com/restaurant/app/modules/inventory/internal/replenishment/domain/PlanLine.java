package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Un producto del mostrador: cuánto hay, hasta cuánto completar y de dónde sale. */
public record PlanLine(
    UUID itemId, BigDecimal onCounter, BigDecimal target, BigDecimal available, List<Take> takes
) {
    public BigDecimal toMove() {
        return takes.stream().map(Take::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** El almacén no alcanza para completar lo pedido. */
    public boolean isShort() {
        return toMove().compareTo(target.subtract(onCounter).max(BigDecimal.ZERO)) < 0;
    }
}
