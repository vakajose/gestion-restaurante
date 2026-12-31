package com.restaurant.app.modules.subscriptions.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Disciplina habilitada por un plan; la prioridad es el orden en que se configuró. */
public record PlanDisciplineDto(
    UUID disciplineId,
    UUID spaceId,
    DisciplineScheduleMode scheduleMode,
    Integer dailyLimit,
    int priority,
    BigDecimal revenueWeightPct
) {
}
