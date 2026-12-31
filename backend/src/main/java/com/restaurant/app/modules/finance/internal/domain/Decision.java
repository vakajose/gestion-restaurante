package com.restaurant.app.modules.finance.internal.domain;

import java.time.Instant;
import java.util.UUID;

/** Quién decidió, cuándo y por qué canal (PIN en caja o sesión remota). */
public record Decision(UUID by, String notes, String channel, Instant at, String refundSource) {

    public static final Decision NONE = new Decision(null, null, null, null, null);
}
