package com.restaurant.app.modules.compensation.internal.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Turno trabajado de una disciplina.
 *
 * @param directed clase dirigida; si no, área abierta
 */
public record ClassShift(
    String key,
    UUID disciplineId,
    boolean directed,
    LocalDate date,
    LocalTime start,
    LocalTime end,
    UUID templateId
) {
}
