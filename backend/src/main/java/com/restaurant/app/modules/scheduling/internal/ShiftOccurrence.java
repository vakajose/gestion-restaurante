package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "shift_occurrences")
class ShiftOccurrence {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "template_id")
    private UUID templateId;

    @Column(name = "shift_date", nullable = false)
    private LocalDate shiftDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "discipline_id", nullable = false)
    private UUID disciplineId;

    @Column(name = "space_id")
    private UUID spaceId;

    @Column(name = "assigned_staff_id")
    private UUID assignedStaffId;

    @Column(name = "original_staff_id")
    private UUID originalStaffId;

    @Enumerated(EnumType.STRING)
    @Column(name = "coverage_status", nullable = false, length = 20)
    private ShiftCoverageStatus coverageStatus = ShiftCoverageStatus.COVERED;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShiftOccurrence() {
    }

    ShiftOccurrence(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID templateId,
        LocalDate shiftDate,
        LocalTime startTime,
        LocalTime endTime,
        UUID disciplineId,
        UUID spaceId,
        UUID assignedStaffId,
        UUID originalStaffId,
        ShiftCoverageStatus coverageStatus,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.templateId = templateId;
        this.shiftDate = shiftDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.disciplineId = disciplineId;
        this.spaceId = spaceId;
        this.assignedStaffId = assignedStaffId;
        this.originalStaffId = originalStaffId;
        this.coverageStatus = coverageStatus;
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
    UUID getTemplateId() { return templateId; }
    LocalDate getShiftDate() { return shiftDate; }
    LocalTime getStartTime() { return startTime; }
    void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    LocalTime getEndTime() { return endTime; }
    void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    UUID getDisciplineId() { return disciplineId; }
    void setDisciplineId(UUID disciplineId) { this.disciplineId = disciplineId; }
    UUID getSpaceId() { return spaceId; }
    void setSpaceId(UUID spaceId) { this.spaceId = spaceId; }
    UUID getAssignedStaffId() { return assignedStaffId; }
    void setAssignedStaffId(UUID assignedStaffId) { this.assignedStaffId = assignedStaffId; }
    UUID getOriginalStaffId() { return originalStaffId; }
    void setOriginalStaffId(UUID originalStaffId) { this.originalStaffId = originalStaffId; }
    ShiftCoverageStatus getCoverageStatus() { return coverageStatus; }
    void setCoverageStatus(ShiftCoverageStatus coverageStatus) { this.coverageStatus = coverageStatus; }
    String getNotes() { return notes; }
    void setNotes(String notes) { this.notes = notes; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }
}
