package com.restaurant.app.modules.inventory.api;

import java.time.Instant;

/** Venta que no descontó stock. {@code countedAt} solo existe si la cubrió un conteo posterior. */
public record PendingDeductionDto(
    String ticketNumber,
    Instant soldAt,
    String products,
    PendingDeductionStatus status,
    Instant countedAt
) {
}
