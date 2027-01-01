package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Lo que puede salir de un almacén. */
public record SourceStock(UUID sourceId, Map<UUID, BigDecimal> available) {}
