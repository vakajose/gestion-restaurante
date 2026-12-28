package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.CompensationPeriodUnit;
import com.restaurant.app.modules.compensation.api.CompensationPolicyConfigDto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "compensation_policies")
class CompensationPolicy {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "compensation_mode", nullable = false, length = 40)
    private CompensationMode compensationMode = CompensationMode.MANUAL_ONLY;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_unit", length = 20)
    private CompensationPeriodUnit periodUnit;

    @Column(name = "rate_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal rateAmount = BigDecimal.ZERO;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_json", nullable = false)
    private CompensationPolicyConfigDto config = CompensationPolicyConfigDto.empty();

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CompensationPolicy() {
    }

    CompensationPolicy(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        CompensationMode compensationMode,
        CompensationPeriodUnit periodUnit,
        BigDecimal rateAmount,
        CompensationPolicyConfigDto config,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.name = name;
        this.compensationMode = compensationMode;
        this.periodUnit = periodUnit;
        this.rateAmount = rateAmount;
        this.config = config != null ? config : CompensationPolicyConfigDto.empty();
        this.active = true;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (id == null) id = UUID.randomUUID();
        if (config == null) config = CompensationPolicyConfigDto.empty();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        if (config == null) config = CompensationPolicyConfigDto.empty();
        updatedAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    UUID getBranchId() { return branchId; }
    void setBranchId(UUID branchId) { this.branchId = branchId; }
    String getName() { return name; }
    void setName(String name) { this.name = name; }
    CompensationMode getCompensationMode() { return compensationMode; }
    void setCompensationMode(CompensationMode compensationMode) { this.compensationMode = compensationMode; }
    CompensationPeriodUnit getPeriodUnit() { return periodUnit; }
    void setPeriodUnit(CompensationPeriodUnit periodUnit) { this.periodUnit = periodUnit; }
    BigDecimal getRateAmount() { return rateAmount; }
    void setRateAmount(BigDecimal rateAmount) { this.rateAmount = rateAmount; }
    CompensationPolicyConfigDto getConfig() { return config != null ? config : CompensationPolicyConfigDto.empty(); }
    void setConfig(CompensationPolicyConfigDto config) { this.config = config != null ? config : CompensationPolicyConfigDto.empty(); }
    boolean isActive() { return active; }
    void setActive(boolean active) { this.active = active; }
    String getNotes() { return notes; }
    void setNotes(String notes) { this.notes = notes; }
    Instant getDeletedAt() { return deletedAt; }
    void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
    UUID getDeletedBy() { return deletedBy; }
    void setDeletedBy(UUID deletedBy) { this.deletedBy = deletedBy; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }

    CompensationPolicySnapshot toSnapshot() {
        return new CompensationPolicySnapshot(id, name, compensationMode, periodUnit, rateAmount, getConfig());
    }
}
