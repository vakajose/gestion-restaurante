package com.restaurant.app.modules.staff.internal;

import com.restaurant.app.modules.staff.api.EngagementType;
import com.restaurant.app.modules.staff.api.StaffCategory;
import com.restaurant.app.modules.staff.api.StaffStatus;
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
@Table(name = "staff_members")
class StaffMember {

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

    @Enumerated(EnumType.STRING)
    @Column(name = "staff_category", nullable = false, length = 30)
    private StaffCategory staffCategory = StaffCategory.COACH;

    @Enumerated(EnumType.STRING)
    @Column(name = "engagement_type", nullable = false, length = 30)
    private EngagementType engagementType = EngagementType.INTERNAL;

    @Column(name = "specialty_summary", length = 160)
    private String specialtySummary;

    @Column(name = "require_attendance_override")
    private Boolean requireAttendanceOverride;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StaffStatus status = StaffStatus.ACTIVE;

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

    protected StaffMember() {
    }

    StaffMember(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID userId,
        String fullName,
        String documentNumber,
        String phone,
        String email,
        StaffCategory staffCategory,
        EngagementType engagementType,
        String specialtySummary,
        Boolean requireAttendanceOverride,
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
        this.staffCategory = staffCategory;
        this.engagementType = engagementType;
        this.specialtySummary = specialtySummary;
        this.requireAttendanceOverride = requireAttendanceOverride;
        this.status = StaffStatus.ACTIVE;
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

    StaffCategory getStaffCategory() {
        return staffCategory;
    }

    void setStaffCategory(StaffCategory staffCategory) {
        this.staffCategory = staffCategory;
    }

    EngagementType getEngagementType() {
        return engagementType;
    }

    void setEngagementType(EngagementType engagementType) {
        this.engagementType = engagementType;
    }

    String getSpecialtySummary() {
        return specialtySummary;
    }

    void setSpecialtySummary(String specialtySummary) {
        this.specialtySummary = specialtySummary;
    }

    Boolean getRequireAttendanceOverride() {
        return requireAttendanceOverride;
    }

    void setRequireAttendanceOverride(Boolean requireAttendanceOverride) {
        this.requireAttendanceOverride = requireAttendanceOverride;
    }

    StaffStatus getStatus() {
        return status;
    }

    void setStatus(StaffStatus status) {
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
        this.status = StaffStatus.INACTIVE;
    }

    void restoreInactive() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.status = StaffStatus.INACTIVE;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
