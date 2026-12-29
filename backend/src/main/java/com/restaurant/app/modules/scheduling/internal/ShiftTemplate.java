package com.restaurant.app.modules.scheduling.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "shift_templates")
class ShiftTemplate {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "discipline_id", nullable = false)
    private UUID disciplineId;

    @Column(name = "space_id")
    private UUID spaceId;

    @Column(name = "default_staff_id")
    private UUID defaultStaffId;

    @Column(name = "title", length = 140)
    private String title;

    @Column(name = "days_of_week_mask", nullable = false)
    private int daysOfWeekMask;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_until")
    private LocalDate effectiveUntil;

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

    protected ShiftTemplate() {
    }

    ShiftTemplate(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID disciplineId,
        UUID spaceId,
        UUID defaultStaffId,
        String title,
        int daysOfWeekMask,
        LocalTime startTime,
        LocalTime endTime,
        LocalDate effectiveFrom,
        LocalDate effectiveUntil,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.disciplineId = disciplineId;
        this.spaceId = spaceId;
        this.defaultStaffId = defaultStaffId;
        this.title = title;
        this.daysOfWeekMask = daysOfWeekMask;
        this.startTime = startTime;
        this.endTime = endTime;
        this.effectiveFrom = effectiveFrom;
        this.effectiveUntil = effectiveUntil;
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
    UUID getDisciplineId() { return disciplineId; }
    void setDisciplineId(UUID disciplineId) { this.disciplineId = disciplineId; }
    UUID getSpaceId() { return spaceId; }
    void setSpaceId(UUID spaceId) { this.spaceId = spaceId; }
    UUID getDefaultStaffId() { return defaultStaffId; }
    void setDefaultStaffId(UUID defaultStaffId) { this.defaultStaffId = defaultStaffId; }
    String getTitle() { return title; }
    void setTitle(String title) { this.title = title; }
    int getDaysOfWeekMask() { return daysOfWeekMask; }
    void setDaysOfWeekMask(int daysOfWeekMask) { this.daysOfWeekMask = daysOfWeekMask; }
    LocalTime getStartTime() { return startTime; }
    void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    LocalTime getEndTime() { return endTime; }
    void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    LocalDate getEffectiveFrom() { return effectiveFrom; }
    void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    LocalDate getEffectiveUntil() { return effectiveUntil; }
    void setEffectiveUntil(LocalDate effectiveUntil) { this.effectiveUntil = effectiveUntil; }
    boolean isActive() { return active; }
    void setActive(boolean active) { this.active = active; }
    String getNotes() { return notes; }
    void setNotes(String notes) { this.notes = notes; }
    Instant getDeletedAt() { return deletedAt; }
    UUID getDeletedBy() { return deletedBy; }
    boolean isDeleted() { return deletedAt != null; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }

    void markDeleted(UUID actorUserId) {
        this.deletedAt = Instant.now();
        this.deletedBy = actorUserId;
        this.active = false;
    }

    void restoreInactive() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.active = false;
    }
}
