package com.restaurant.app.core.audit.api;

import java.time.Instant;
import java.util.UUID;

public record TenantAuditLogDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID actorUserId,
    String actorUsername,
    String action,
    AuditCategory category,
    AuditSeverity severity,
    String targetType,
    String targetId,
    String detailsJson,
    String ipAddress,
    String userAgent,
    Instant createdAt
) {
}
