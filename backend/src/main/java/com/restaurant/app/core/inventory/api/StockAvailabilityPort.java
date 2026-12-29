package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface StockAvailabilityPort {

    StockAvailabilityResult checkSellableAvailability(
        UUID tenantId,
        UUID branchId,
        List<SellableStockDemand> demands
    );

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
