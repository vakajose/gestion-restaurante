package com.restaurant.app.modules.compensation.internal.application;

import com.restaurant.app.modules.compensation.internal.domain.AttributionSource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Cómo quedó contado un ingreso de un plan con disciplinas.
 *
 * @param source  vacío si está pendiente de revisión
 * @param options disciplinas del plan, entre las que se puede elegir
 */
public record VisitReview(
    UUID attendanceId,
    Instant checkedInAt,
    UUID customerId,
    AttributionSource source,
    List<UUID> disciplineIds,
    List<Option> options,
    String notes,
    boolean adjustable
) {
    public record Option(UUID disciplineId, String name) {
    }
}
