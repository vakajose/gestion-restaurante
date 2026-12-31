package com.restaurant.app.modules.subscriptions.api;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Horario habitual de un contrato: un turno fijo o una franja propia.
 *
 * @param daysOfWeek MON a SUN; vacío = todos los días
 */
public record ContractScheduleDto(
    UUID disciplineId,
    UUID shiftTemplateId,
    LocalTime from,
    LocalTime to,
    List<String> daysOfWeek,
    UUID spaceId
) {
}
