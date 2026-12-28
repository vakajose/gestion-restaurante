package com.restaurant.app.modules.compensation.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "staff_policy_assignments")
class StaffPolicyAssignment {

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

    @Column(name = "policy_id", nullable = false)
    private UUID policyId;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_until")
    private LocalDate effectiveUntil;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StaffPolicyAssignment() {
    }

    StaffPolicyAssignment(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID staffMemberId,
        UUID disciplineId,
        UUID policyId,
        LocalDate effectiveFrom,
        String notes,
        UUID createdBy
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.staffMemberId = staffMemberId;
        this.disciplineId = disciplineId;
        this.policyId = policyId;
        this.effectiveFrom = effectiveFrom;
        this.notes = notes;
        this.createdBy = createdBy;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    UUID getBranchId() { return branchId; }
    UUID getStaffMemberId() { return staffMemberId; }
    UUID getDisciplineId() { return disciplineId; }
    UUID getPolicyId() { return policyId; }
    LocalDate getEffectiveFrom() { return effectiveFrom; }
    LocalDate getEffectiveUntil() { return effectiveUntil; }
    void setEffectiveUntil(LocalDate effectiveUntil) { this.effectiveUntil = effectiveUntil; }
    String getNotes() { return notes; }
    void setNotes(String notes) { this.notes = notes; }
    UUID getCreatedBy() { return createdBy; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }

    boolean isCurrent() {
        return effectiveUntil == null;
    }

    boolean isEffectiveOn(LocalDate date) {
        if (date == null) return isCurrent();
        boolean afterOrEqStart = effectiveFrom == null || !date.isBefore(effectiveFrom);
        boolean beforeOrEqEnd = effectiveUntil == null || !date.isAfter(effectiveUntil);
        return afterOrEqStart && beforeOrEqEnd;
    }
}
