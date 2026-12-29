package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class InventoryStrategyFactory {

    private final List<InventoryDeductionStrategy> strategies;

    InventoryStrategyFactory(List<InventoryDeductionStrategy> strategies) {
        this.strategies = strategies;
    }

    public InventoryDeductionStrategy getStrategy(CatalogConsumptionPolicy policy) {
        CatalogConsumptionPolicy effective = policy != null ? policy : CatalogConsumptionPolicy.BOM_RECIPE;
        for (InventoryDeductionStrategy s : strategies) {
            if (s.supports(effective)) {
                return s;
            }
        }
        throw new IllegalArgumentException("Estrategia de inventario no soportada: " + effective);
    }
}
