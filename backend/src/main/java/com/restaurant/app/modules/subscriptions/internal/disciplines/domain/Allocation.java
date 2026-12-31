package com.restaurant.app.modules.subscriptions.internal.disciplines.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record Allocation(UUID disciplineId, UUID spaceId, boolean referential, Integer dailyLimit, BigDecimal weightPct) {
}
