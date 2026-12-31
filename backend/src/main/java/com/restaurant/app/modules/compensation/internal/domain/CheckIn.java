package com.restaurant.app.modules.compensation.internal.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * @param local  hora del ingreso en la zona de la sucursal
 * @param plan   disciplinas del plan contratado; vacío si el plan no las configura
 */
public record CheckIn(
    UUID id,
    UUID customerId,
    UUID subscriptionId,
    Instant instant,
    LocalDateTime local,
    List<PlanDiscipline> plan,
    List<HabitualSchedule> schedules,
    List<UUID> operatorDisciplines
) {
}
