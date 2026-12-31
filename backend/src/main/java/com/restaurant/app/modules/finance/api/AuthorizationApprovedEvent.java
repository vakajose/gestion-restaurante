package com.restaurant.app.modules.finance.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Autorización de turno aprobada (PIN in-situ o sesión remota). Se publica dentro de la transacción
 * de aprobación: un {@code @EventListener} que falle revierte la aprobación completa.
 */
public record AuthorizationApprovedEvent(
    UUID authorizationId,
    UUID tenantId,
    UUID branchId,
    UUID cashShiftId,
    String requestType,
    UUID referenceId,
    UUID requestedBy,
    UUID approvedBy,
    Instant approvedAt,
    Map<String, Object> payload
) {}
