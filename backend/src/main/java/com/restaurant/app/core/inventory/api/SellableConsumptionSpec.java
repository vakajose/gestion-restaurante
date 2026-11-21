package com.restaurant.app.core.inventory.api;

import java.util.List;
import java.util.UUID;

public record SellableConsumptionSpec(
    UUID sellableId,
    CatalogConsumptionPolicy policy,
    Boolean allowNegativeStockOverride,
    List<ConsumptionLine> lines
) {
    public SellableConsumptionSpec {
        lines = lines != null ? List.copyOf(lines) : List.of();
    }
}
