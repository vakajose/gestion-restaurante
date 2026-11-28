package com.restaurant.app.core.audit.api;

/**
 * Envoltorio de evento de auditoría de seguridad inmediato (pre-excepción o filtro HTTP)
 * procesado vía {@code @EventListener + @Async} en transacción independiente {@code REQUIRES_NEW}
 * para garantizar su persistencia incluso cuando la operación de origen falla o hace rollback.
 */
public record ImmediateSecurityAuditEvent(TenantAuditEvent payload) {
}
