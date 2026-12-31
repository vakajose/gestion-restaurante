package com.restaurant.app.modules.subscriptions.api;

import java.math.BigDecimal;
import java.util.UUID;

public record PlanDisciplineRequest(
    UUID disciplineId,
    UUID spaceId,
    DisciplineScheduleMode scheduleMode,
    Integer dailyLimit,
    BigDecimal revenueWeightPct
) {
}
