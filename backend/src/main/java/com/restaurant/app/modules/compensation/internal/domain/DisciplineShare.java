package com.restaurant.app.modules.compensation.internal.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/** Parte de un contrato que corresponde a una disciplina y entre cuántos ingresos se reparte. */
public record DisciplineShare(BigDecimal weightPct, long validInPeriod, Map<LocalDate, Long> validByDay) {
}
