package com.restaurant.app.modules.catalog.internal;

import java.util.UUID;

/**
 * Evento interno de catálogo para invalidar cachés Caffeine de catálogo por tenant/sucursal en {@code AFTER_COMMIT}.
 */
record CatalogCacheInvalidatedEvent(UUID tenantId, UUID branchId) {
}
