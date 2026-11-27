package com.restaurant.app.core.inventory.api;

import java.util.UUID;

/**
 * Evento publicado cuando cambia el costo base o promedio de un ítem de inventario,
 * permitiendo invalidar cachés de costos base en el módulo de catálogo en {@code AFTER_COMMIT}.
 */
public record InventoryCostChangedEvent(UUID tenantId, UUID branchId) {
}
