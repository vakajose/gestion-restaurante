package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.CompensationPeriodUnit;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "staff_compensation_policies")
class StaffCompensationPolicy {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "staff_member_id", nullable = false)
    private UUID staffMemberId;

    @Column(name = "discipline_id")
    private UUID disciplineId;

    @Enumerated(EnumType.STRING)
    @Column(name = "compensation_mode", nullable = false, length = 30)
    private CompensationMode compensationMode = CompensationMode.MANUAL_ONLY;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_unit", length = 20)
    private CompensationPeriodUnit periodUnit;

    @Column(name = "rate_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal rateAmount = BigDecimal.ZERO;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StaffCompensationPolicy() {
    }

    StaffCompensationPolicy(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID staffMemberId,
        UUID disciplineId,
        CompensationMode compensationMode,
        CompensationPeriodUnit periodUnit,
        BigDecimal rateAmount,
        LocalDate effectiveFrom,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.staffMemberId = staffMemberId;
        this.disciplineId = disciplineId;
        this.compensationMode = compensationMode;
        this.periodUnit = periodUnit;
        this.rateAmount = rateAmount;
        this.effectiveFrom = effectiveFrom;
        this.active = true;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    UUID getBranchId() { return branchId; }
    void setBranchId(UUID branchId) { this.branchId = branchId; }
    UUID getStaffMemberId() { return staffMemberId; }
    UUID getDisciplineId() { return disciplineId; }
    CompensationMode getCompensationMode() { return compensationMode; }
    void setCompensationMode(CompensationMode compensationMode) { this.compensationMode = compensationMode; }
    CompensationPeriodUnit getPeriodUnit() { return periodUnit; }
    void setPeriodUnit(CompensationPeriodUnit periodUnit) { this.periodUnit = periodUnit; }
    BigDecimal getRateAmount() { return rateAmount; }
    void setRateAmount(BigDecimal rateAmount) { this.rateAmount = rateAmount; }
    LocalDate getEffectiveFrom() { return effectiveFrom; }
    void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    boolean isActive() { return active; }
    void setActive(boolean active) { this.active = active; }
    String getNotes() { return notes; }
    void setNotes(String notes) { this.notes = notes; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }
}
