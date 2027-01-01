package com.restaurant.app.modules.inventory.internal.replenishment.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Puerto de salida: productos del inventario y lo que se vendió de cada uno. */
public interface ProductDirectory {

    record Product(UUID id, String code, String name, String unit) {}

    List<Product> allOf(UUID tenantId);

    Map<UUID, BigDecimal> soldSince(UUID tenantId, UUID branchId, Instant since);
}
