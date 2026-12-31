package com.restaurant.app.modules.compensation.internal.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param referential la disciplina tiene horario de referencia; si no, es libre
 */
public record PlanDiscipline(UUID disciplineId, boolean referential, Integer dailyLimit, int priority, BigDecimal weightPct) {
}
