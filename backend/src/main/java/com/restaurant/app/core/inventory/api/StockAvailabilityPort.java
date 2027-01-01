package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StockAvailabilityPort {

    StockAvailabilityResult checkSellableAvailability(
        UUID tenantId,
        UUID branchId,
        List<SellableStockDemand> demands
    );

    /**
     * Cuántas unidades de cada producto de venta directa alcanza a cubrir el mostrador de quien consulta.
     * Sin entrada, el inventario no limita el cupo de ese producto (ADR-0045 §4.2).
     */
    default Map<UUID, Integer> counterServings(UUID tenantId, UUID branchId, Collection<UUID> sellableIds) {
        return Map.of();
    }

    record SellableStockDemand(
        UUID sellableId,
        String sellableName,
        int quantity,
        List<UUID> componentDishIds,
        List<ModifierStockDemand> modifiers
    ) {
        public SellableStockDemand {
            componentDishIds = componentDishIds != null ? List.copyOf(componentDishIds) : List.of();
            modifiers = modifiers != null ? List.copyOf(modifiers) : List.of();
        }
    }

    record ModifierStockDemand(
        UUID inventoryItemId,
        String modifierName,
        BigDecimal quantityPerUnit
    ) {
    }

    record StockAvailabilityResult(
        boolean available,
        List<String> deficitMessages,
        List<String> warningMessages
    ) {
        public StockAvailabilityResult {
            deficitMessages = deficitMessages != null ? List.copyOf(deficitMessages) : List.of();
            warningMessages = warningMessages != null ? List.copyOf(warningMessages) : List.of();
        }
    }
}
