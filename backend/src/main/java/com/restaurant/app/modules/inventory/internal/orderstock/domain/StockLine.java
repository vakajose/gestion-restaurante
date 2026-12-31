package com.restaurant.app.modules.inventory.internal.orderstock.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Qué pasó con un producto. {@code countedAt} solo existe si lo cubrió un conteo. */
public record StockLine(UUID itemId, BigDecimal quantity, ItemOutcome outcome, Instant countedAt) {
}
