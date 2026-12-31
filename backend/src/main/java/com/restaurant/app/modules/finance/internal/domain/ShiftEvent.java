package com.restaurant.app.modules.finance.internal.domain;

import java.time.Instant;
import java.util.UUID;

/** Hecho del historial del turno: qué pasó, quién lo hizo, por qué y cuándo. */
public record ShiftEvent(ShiftEventType type, UUID actorId, String reason, Instant occurredAt) {}
