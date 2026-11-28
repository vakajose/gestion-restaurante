package com.restaurant.app.modules.company.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "tenant_program_overrides")
@IdClass(TenantProgramOverride.Pk.class)
class TenantProgramOverride {

    @Id
    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Id
    @Column(name = "program_code", length = 64, nullable = false)
    private String programCode;

    @Column(name = "effect", length = 16, nullable = false)
    private String effect;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "updated_by_admin_id")
    private UUID updatedByAdminId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TenantProgramOverride() {
    }

    TenantProgramOverride(UUID tenantId, String programCode, String effect, String reason, UUID updatedByAdminId) {
        this.tenantId = tenantId;
        this.programCode = programCode;
        this.effect = effect;
        this.reason = reason;
        this.updatedByAdminId = updatedByAdminId;
    }

    @PrePersist
    @PreUpdate
    void touchUpdatedAt() {
        this.updatedAt = Instant.now();
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getProgramCode() {
        return programCode;
    }

    public String getEffect() {
        return effect;
    }

    public void setEffect(String effect) {
        this.effect = effect;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public UUID getUpdatedByAdminId() {
        return updatedByAdminId;
    }

    public void setUpdatedByAdminId(UUID updatedByAdminId) {
        this.updatedByAdminId = updatedByAdminId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public static class Pk implements Serializable {
        private static final long serialVersionUID = 1L;
        private UUID tenantId;
        private String programCode;

        public Pk() {
        }

        public Pk(UUID tenantId, String programCode) {
            this.tenantId = tenantId;
            this.programCode = programCode;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Pk pk)) return false;
            return Objects.equals(tenantId, pk.tenantId)
                && Objects.equals(programCode, pk.programCode);
        }

        @Override
        public int hashCode() {
            return Objects.hash(tenantId, programCode);
        }
    }
}
