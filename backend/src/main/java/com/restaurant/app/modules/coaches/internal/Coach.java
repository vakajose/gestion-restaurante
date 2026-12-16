package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.modules.coaches.api.CoachScheduleMode;
import com.restaurant.app.modules.coaches.api.CoachStatus;
import com.restaurant.app.modules.coaches.api.CommissionType;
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
import java.util.UUID;

@Entity
@Table(name = "coaches")
class Coach {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    @Column(name = "document_number", length = 50)
    private String documentNumber;

    @Column(name = "phone", length = 40)
    private String phone;

    @Column(name = "email", length = 160)
    private String email;

    @Column(name = "specialty", length = 120)
    private String specialty;

    @Enumerated(EnumType.STRING)
    @Column(name = "schedule_mode", nullable = false, length = 30)
    private CoachScheduleMode scheduleMode = CoachScheduleMode.PER_SESSION;

    @Enumerated(EnumType.STRING)
    @Column(name = "commission_type", nullable = false, length = 30)
    private CommissionType commissionType = CommissionType.PERCENTAGE;

    @Column(name = "commission_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal commissionValue = BigDecimal.ZERO;

    @Column(name = "base_salary", nullable = false, precision = 12, scale = 2)
    private BigDecimal baseSalary = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CoachStatus status = CoachStatus.ACTIVE;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Coach() {
    }

    Coach(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID userId,
        String fullName,
        String documentNumber,
        String phone,
        String email,
        String specialty,
        CoachScheduleMode scheduleMode,
        CommissionType commissionType,
        BigDecimal commissionValue,
        BigDecimal baseSalary,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.userId = userId;
        this.fullName = fullName;
        this.documentNumber = documentNumber;
        this.phone = phone;
        this.email = email;
        this.specialty = specialty;
        this.scheduleMode = scheduleMode;
        this.commissionType = commissionType;
        this.commissionValue = commissionValue;
        this.baseSalary = baseSalary;
        this.status = CoachStatus.ACTIVE;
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

    UUID getId() {
        return id;
    }

    UUID getTenantId() {
        return tenantId;
    }

    UUID getBranchId() {
        return branchId;
    }

    void setBranchId(UUID branchId) {
        this.branchId = branchId;
    }

    UUID getUserId() {
        return userId;
    }

    void setUserId(UUID userId) {
        this.userId = userId;
    }

    String getFullName() {
        return fullName;
    }

    void setFullName(String fullName) {
        this.fullName = fullName;
    }

    String getDocumentNumber() {
        return documentNumber;
    }

    void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    String getPhone() {
        return phone;
    }

    void setPhone(String phone) {
        this.phone = phone;
    }

    String getEmail() {
        return email;
    }

    void setEmail(String email) {
        this.email = email;
    }

    String getSpecialty() {
        return specialty;
    }

    void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    CoachScheduleMode getScheduleMode() {
        return scheduleMode;
    }

    void setScheduleMode(CoachScheduleMode scheduleMode) {
        this.scheduleMode = scheduleMode;
    }

    CommissionType getCommissionType() {
        return commissionType;
    }

    void setCommissionType(CommissionType commissionType) {
        this.commissionType = commissionType;
    }

    BigDecimal getCommissionValue() {
        return commissionValue;
    }

    void setCommissionValue(BigDecimal commissionValue) {
        this.commissionValue = commissionValue;
    }

    BigDecimal getBaseSalary() {
        return baseSalary;
    }

    void setBaseSalary(BigDecimal baseSalary) {
        this.baseSalary = baseSalary;
    }

    CoachStatus getStatus() {
        return status;
    }

    void setStatus(CoachStatus status) {
        this.status = status;
    }

    String getNotes() {
        return notes;
    }

    void setNotes(String notes) {
        this.notes = notes;
    }

    Instant getDeletedAt() {
        return deletedAt;
    }

    UUID getDeletedBy() {
        return deletedBy;
    }

    boolean isDeleted() {
        return deletedAt != null;
    }

    void markDeleted(UUID actorUserId) {
        this.deletedAt = Instant.now();
        this.deletedBy = actorUserId;
        this.status = CoachStatus.INACTIVE;
    }

    void restoreInactive() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.status = CoachStatus.INACTIVE;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
