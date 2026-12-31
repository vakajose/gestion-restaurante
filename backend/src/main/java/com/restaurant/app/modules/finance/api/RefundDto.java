package com.restaurant.app.modules.finance.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Devolución registrada en un turno (especificación §3.3). */
public record RefundDto(
    UUID id,
    UUID orderId,
    String ticketNumber,
    BigDecimal amount,
    String method,
    String source,
    String reason,
    boolean fromEarlierShift,
    String requestedByName,
    String authorizedByName,
    Instant createdAt
) {}
