package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Lo que hay en un mostrador y su configuración diaria (producto, completar hasta). */
public record CounterStockLevels(UUID counterId, Map<UUID, BigDecimal> onHand, Map<UUID, BigDecimal> targets) {}
