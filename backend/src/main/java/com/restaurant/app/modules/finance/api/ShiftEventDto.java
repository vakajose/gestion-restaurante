package com.restaurant.app.modules.finance.api;

import java.time.Instant;

/** Hecho del historial de un turno. */
public record ShiftEventDto(String type, String actorName, String reason, Instant occurredAt) {}
