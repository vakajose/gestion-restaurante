package com.restaurant.app.core.audit.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tenant_audit_logs")
@IdClass(TenantAuditLogId.class)
class TenantAuditLog {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Id
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_username", length = 120)
    private String actorUsername;

    @Column(name = "action", nullable = false, length = 80)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 40)
    private AuditCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private AuditSeverity severity;

    @Column(name = "target_type", length = 60)
    private String targetType;

    @Column(name = "target_id", length = 120)
    private String targetId;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    protected TenantAuditLog() {
    }

    TenantAuditLog(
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
        this.id = UUID.randomUUID();
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.actorUserId = actorUserId;
        this.actorUsername = actorUsername;
        this.action = action;
        this.category = category != null ? category : AuditCategory.SECURITY;
        this.severity = severity != null ? severity : AuditSeverity.INFO;
        this.targetType = targetType;
        this.targetId = targetId;
        this.detailsJson = detailsJson;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
    }

    UUID getId() {
        return id;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    UUID getTenantId() {
        return tenantId;
    }

    UUID getBranchId() {
        return branchId;
    }

    UUID getActorUserId() {
        return actorUserId;
    }

    String getActorUsername() {
        return actorUsername;
    }

    String getAction() {
        return action;
    }

    AuditCategory getCategory() {
        return category;
    }

    AuditSeverity getSeverity() {
        return severity;
    }

    String getTargetType() {
        return targetType;
    }

    String getTargetId() {
        return targetId;
    }

    String getDetailsJson() {
        return detailsJson;
    }

    String getIpAddress() {
        return ipAddress;
    }

    String getUserAgent() {
        return userAgent;
    }
}
