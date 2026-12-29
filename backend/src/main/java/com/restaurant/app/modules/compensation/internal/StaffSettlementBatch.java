package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.CompensationPolicyConfigDto;
import com.restaurant.app.modules.compensation.api.SettlementStatus;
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
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "staff_settlement_batches")
class StaffSettlementBatch {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "staff_member_id", nullable = false)
    private UUID staffMemberId;

    @Column(name = "period_from", nullable = false)
    private LocalDate periodFrom;

    @Column(name = "period_to", nullable = false)
    private LocalDate periodTo;

    @Column(name = "shifts_covered_count", nullable = false)
    private int shiftsCoveredCount;

    @Column(name = "hours_worked", nullable = false, precision = 8, scale = 2)
    private BigDecimal hoursWorked = BigDecimal.ZERO;

    @Column(name = "valid_attendances_count", nullable = false)
    private int validAttendancesCount;

    @Column(name = "unique_customers_count", nullable = false)
    private int uniqueCustomersCount;

    @Column(name = "had_overlaps", nullable = false)
    private boolean hadOverlaps;

    @Column(name = "dedup_window_minutes", nullable = false)
    private int dedupWindowMinutes;

    @Column(name = "calculated_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal calculatedAmount = BigDecimal.ZERO;

    @Column(name = "manual_adjustment", nullable = false, precision = 12, scale = 2)
    private BigDecimal manualAdjustment = BigDecimal.ZERO;

    @Column(name = "final_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal finalAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SettlementStatus status = SettlementStatus.DRAFT;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "paid_by")
    private UUID paidBy;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "policy_id")
    private UUID policyId;

    @Column(name = "policy_name", length = 120)
    private String policyName;

    @Enumerated(EnumType.STRING)
    @Column(name = "applied_mode", length = 40)
    private CompensationMode appliedMode;

    @Column(name = "applied_mode_label", length = 120)
    private String appliedModeLabel;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "policy_config_snapshot_json")
    private CompensationPolicyConfigDto policyConfigSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence_snapshot_json")
    private SettlementEvidenceSnapshot evidenceSnapshot;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StaffSettlementBatch() {
    }

    StaffSettlementBatch(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID staffMemberId,
        LocalDate periodFrom,
        LocalDate periodTo,
        int shiftsCoveredCount,
        BigDecimal hoursWorked,
        int validAttendancesCount,
        int uniqueCustomersCount,
        boolean hadOverlaps,
        int dedupWindowMinutes,
        BigDecimal calculatedAmount,
        BigDecimal manualAdjustment,
        BigDecimal finalAmount,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.staffMemberId = staffMemberId;
        this.periodFrom = periodFrom;
        this.periodTo = periodTo;
        this.shiftsCoveredCount = shiftsCoveredCount;
        this.hoursWorked = hoursWorked;
        this.validAttendancesCount = validAttendancesCount;
        this.uniqueCustomersCount = uniqueCustomersCount;
        this.hadOverlaps = hadOverlaps;
        this.dedupWindowMinutes = dedupWindowMinutes;
        this.calculatedAmount = calculatedAmount;
        this.manualAdjustment = manualAdjustment;
        this.finalAmount = finalAmount;
        this.status = SettlementStatus.DRAFT;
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
    UUID getStaffMemberId() { return staffMemberId; }
    LocalDate getPeriodFrom() { return periodFrom; }
    LocalDate getPeriodTo() { return periodTo; }
    int getShiftsCoveredCount() { return shiftsCoveredCount; }
    BigDecimal getHoursWorked() { return hoursWorked; }
    int getValidAttendancesCount() { return validAttendancesCount; }
    int getUniqueCustomersCount() { return uniqueCustomersCount; }
    boolean isHadOverlaps() { return hadOverlaps; }
    int getDedupWindowMinutes() { return dedupWindowMinutes; }
    BigDecimal getCalculatedAmount() { return calculatedAmount; }
    BigDecimal getManualAdjustment() { return manualAdjustment; }
    void setManualAdjustment(BigDecimal manualAdjustment) { this.manualAdjustment = manualAdjustment; }
    BigDecimal getFinalAmount() { return finalAmount; }
    void setFinalAmount(BigDecimal finalAmount) { this.finalAmount = finalAmount; }
    SettlementStatus getStatus() { return status; }
    void setStatus(SettlementStatus status) { this.status = status; }
    Instant getApprovedAt() { return approvedAt; }
    void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    UUID getApprovedBy() { return approvedBy; }
    void setApprovedBy(UUID approvedBy) { this.approvedBy = approvedBy; }
    Instant getPaidAt() { return paidAt; }
    void setPaidAt(Instant paidAt) { this.paidAt = paidAt; }
    UUID getPaidBy() { return paidBy; }
    void setPaidBy(UUID paidBy) { this.paidBy = paidBy; }
    String getNotes() { return notes; }
    void setNotes(String notes) { this.notes = notes; }
    UUID getPolicyId() { return policyId; }
    void setPolicyId(UUID policyId) { this.policyId = policyId; }
    String getPolicyName() { return policyName; }
    void setPolicyName(String policyName) { this.policyName = policyName; }
    CompensationMode getAppliedMode() { return appliedMode; }
    void setAppliedMode(CompensationMode appliedMode) { this.appliedMode = appliedMode; }
    String getAppliedModeLabel() { return appliedModeLabel; }
    void setAppliedModeLabel(String appliedModeLabel) { this.appliedModeLabel = appliedModeLabel; }
    CompensationPolicyConfigDto getPolicyConfigSnapshot() { return policyConfigSnapshot; }
    void setPolicyConfigSnapshot(CompensationPolicyConfigDto policyConfigSnapshot) { this.policyConfigSnapshot = policyConfigSnapshot; }
    SettlementEvidenceSnapshot getEvidenceSnapshot() { return evidenceSnapshot; }
    void setEvidenceSnapshot(SettlementEvidenceSnapshot evidenceSnapshot) { this.evidenceSnapshot = evidenceSnapshot; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }
}
