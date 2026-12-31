package com.restaurant.app.core.recovery.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Datos que identifican el proceso fallido ante una persona.
 *
 * @param referenceId venta o cliente al que pertenece; un proceso se registra una sola vez por referencia
 * @param label       ticket o nombre visible
 * @param detail      productos u otra descripción breve; puede ser nulo
 */
public record ProcessSubject(
    UUID tenantId,
    UUID branchId,
    UUID referenceId,
    String label,
    String detail,
    Instant occurredAt
) {
}
