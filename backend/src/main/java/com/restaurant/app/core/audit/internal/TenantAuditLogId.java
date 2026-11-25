package com.restaurant.app.core.audit.internal;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Clave primaria compuesta {@code (id, created_at)} requerida por PostgreSQL 16
 * para tablas particionadas declarativamente por rango sobre {@code created_at}.
 */
public class TenantAuditLogId implements Serializable {

    private UUID id;
    private Instant createdAt;

    public TenantAuditLogId() {
    }

    public TenantAuditLogId(UUID id, Instant createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TenantAuditLogId that)) {
            return false;
        }
        return Objects.equals(id, that.id) && Objects.equals(createdAt, that.createdAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, createdAt);
    }
}
