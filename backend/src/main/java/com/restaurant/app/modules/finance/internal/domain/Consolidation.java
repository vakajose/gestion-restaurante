package com.restaurant.app.modules.finance.internal.domain;

import java.time.Instant;
import java.util.UUID;

public record Consolidation(UUID by, Instant at, String notes) {

    public static final Consolidation NONE = new Consolidation(null, null, null);
}
