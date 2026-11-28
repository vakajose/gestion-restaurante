package com.restaurant.app.core.audit.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Evento desacoplado de auditoría multi-tenant consumido de forma no bloqueante por {@code core.audit}.
 * - {@code immediate = false}: procesado vía {@code @ApplicationModuleListener} tras {@code AFTER_COMMIT}.
 * - {@code immediate = true}: procesado vía {@code @EventListener + @Async} en transacción {@code REQUIRES_NEW}
 *   para eventos críticos ocurridos dentro de flujos que lanzan excepción y hacen rollback
 *   (ej. {@code SUSPICIOUS_TOKEN_REUSE_DETECTED}, {@code LOGIN_FAILED}, {@code RATE_LIMIT_EXCEEDED}).
 */
public record TenantAuditEvent(
    UUID tenantId,
    UUID branchId,
    UUID actorUserId,
    String actorUsername,
    String action,
    AuditCategory category,
    AuditSeverity severity,
    String targetType,
    String targetId,
    Map<String, ?> details,
    String ipAddress,
    String userAgent,
    Instant occurredAt,
    boolean immediate
) {

    public static TenantAuditEvent normal(
        UUID tenantId,
        UUID branchId,
        UUID actorUserId,
        String actorUsername,
        String action,
        AuditCategory category,
        AuditSeverity severity,
        String targetType,
        String targetId,
        Map<String, ?> details,
        String ipAddress,
        String userAgent
    ) {
        return new TenantAuditEvent(
            tenantId,
            branchId,
            actorUserId,
            actorUsername,
            action,
            category,
            severity,
            targetType,
            targetId,
            details,
            ipAddress,
            userAgent,
            Instant.now(),
            false
        );
    }

    public static TenantAuditEvent critical(
        UUID tenantId,
        UUID branchId,
        UUID actorUserId,
        String actorUsername,
        String action,
        AuditCategory category,
        AuditSeverity severity,
        String targetType,
        String targetId,
        Map<String, ?> details,
        String ipAddress,
        String userAgent
    ) {
        return new TenantAuditEvent(
            tenantId,
            branchId,
            actorUserId,
            actorUsername,
            action,
            category,
            severity,
            targetType,
            targetId,
            details,
            ipAddress,
            userAgent,
            Instant.now(),
            true
        );
    }
}
