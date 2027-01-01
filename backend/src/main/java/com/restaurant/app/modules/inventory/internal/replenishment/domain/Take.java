package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.util.UUID;

/** Lo que sale de un almacén. */
public record Take(UUID sourceId, BigDecimal quantity) {}
