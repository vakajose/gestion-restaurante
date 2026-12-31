package com.restaurant.app.modules.compensation.internal.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

/** Horario habitual del contrato. Sin días, vale todos. */
public record HabitualSchedule(UUID disciplineId, UUID shiftTemplateId, LocalTime from, LocalTime to, Set<DayOfWeek> days) {
}
