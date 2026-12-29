package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.DisciplineMode;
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
@Table(name = "disciplines")
class Discipline {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "code", length = 40)
    private String code;

    @Column(name = "color_hex", nullable = false, length = 16)
    private String colorHex = "#0EA5E9";

    @Column(name = "icon", nullable = false, length = 40)
    private String icon = "fitness";

    @Enumerated(EnumType.STRING)
    @Column(name = "discipline_mode", nullable = false, length = 30)
    private DisciplineMode disciplineMode = DisciplineMode.DIRECTED_CLASS;

    @Column(name = "is_default_open", nullable = false)
    private boolean defaultOpen;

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

    protected Discipline() {
    }

    Discipline(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        String code,
        String colorHex,
        String icon,
        DisciplineMode disciplineMode,
        boolean defaultOpen,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.name = name;
        this.code = code;
        this.colorHex = (colorHex != null && !colorHex.isBlank()) ? colorHex.trim() : "#0EA5E9";
        this.icon = (icon != null && !icon.isBlank()) ? icon.trim() : "fitness";
        this.disciplineMode = disciplineMode != null ? disciplineMode : DisciplineMode.DIRECTED_CLASS;
        this.defaultOpen = defaultOpen;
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
    void setBranchId(UUID branchId) { this.branchId = branchId; }
    String getName() { return name; }
    void setName(String name) { this.name = name; }
    String getCode() { return code; }
    void setCode(String code) { this.code = code; }
    String getColorHex() { return colorHex; }
    void setColorHex(String colorHex) { this.colorHex = colorHex; }
    String getIcon() { return icon; }
    void setIcon(String icon) { this.icon = icon; }
    DisciplineMode getDisciplineMode() { return disciplineMode; }
    void setDisciplineMode(DisciplineMode disciplineMode) { this.disciplineMode = disciplineMode; }
    boolean isDefaultOpen() { return defaultOpen; }
    void setDefaultOpen(boolean defaultOpen) { this.defaultOpen = defaultOpen; }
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
        this.defaultOpen = false;
    }

    void restoreInactive() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.status = SchedulingStatus.INACTIVE;
        this.defaultOpen = false;
    }
}
