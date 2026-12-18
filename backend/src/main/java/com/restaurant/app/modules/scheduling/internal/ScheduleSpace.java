package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.SchedulingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "schedule_spaces")
class ScheduleSpace {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "capacity")
    private Integer capacity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SchedulingStatus status = SchedulingStatus.ACTIVE;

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

    protected ScheduleSpace() {
    }

    ScheduleSpace(UUID id, UUID tenantId, UUID branchId, String name, Integer capacity, String notes) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.name = name;
        this.capacity = capacity;
        this.status = SchedulingStatus.ACTIVE;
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
    String getName() { return name; }
    void setName(String name) { this.name = name; }
    Integer getCapacity() { return capacity; }
    void setCapacity(Integer capacity) { this.capacity = capacity; }
    SchedulingStatus getStatus() { return status; }
    void setStatus(SchedulingStatus status) { this.status = status; }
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
        this.status = SchedulingStatus.INACTIVE;
    }

    void restoreInactive() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.status = SchedulingStatus.INACTIVE;
    }
}
