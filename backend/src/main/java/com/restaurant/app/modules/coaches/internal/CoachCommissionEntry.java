package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.modules.coaches.api.CommissionSettlementStatus;
import com.restaurant.app.modules.coaches.api.CommissionSourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "coach_commission_entries")
class CoachCommissionEntry {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "coach_id", nullable = false)
    private UUID coachId;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private CommissionSourceType sourceType = CommissionSourceType.SESSION;

    @Column(name = "source_reference", length = 120)
    private String sourceReference;

    @Column(name = "customer_name", length = 160)
    private String customerName;

    @Column(name = "service_name", nullable = false, length = 160)
    private String serviceName;

    @Column(name = "gross_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossAmount = BigDecimal.ZERO;

    @Column(name = "commission_rate_or_fixed", nullable = false, precision = 12, scale = 2)
    private BigDecimal commissionRateOrFixed = BigDecimal.ZERO;

    @Column(name = "commission_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal commissionAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "settlement_status", nullable = false, length = 20)
    private CommissionSettlementStatus settlementStatus = CommissionSettlementStatus.PENDING;

    @Column(name = "settled_at")
    private Instant settledAt;

    @Column(name = "settled_by")
    private UUID settledBy;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CoachCommissionEntry() {
    }

    CoachCommissionEntry(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID coachId,
        LocalDate entryDate,
        CommissionSourceType sourceType,
        String sourceReference,
        String customerName,
        String serviceName,
        BigDecimal grossAmount,
        BigDecimal commissionRateOrFixed,
        BigDecimal commissionAmount,
        String notes
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.coachId = coachId;
        this.entryDate = entryDate;
        this.sourceType = sourceType;
        this.sourceReference = sourceReference;
        this.customerName = customerName;
        this.serviceName = serviceName;
        this.grossAmount = grossAmount;
        this.commissionRateOrFixed = commissionRateOrFixed;
        this.commissionAmount = commissionAmount;
        this.settlementStatus = CommissionSettlementStatus.PENDING;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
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

    UUID getCoachId() {
        return coachId;
    }

    LocalDate getEntryDate() {
        return entryDate;
    }

    CommissionSourceType getSourceType() {
        return sourceType;
    }

    String getSourceReference() {
        return sourceReference;
    }

    String getCustomerName() {
        return customerName;
    }

    String getServiceName() {
        return serviceName;
    }

    BigDecimal getGrossAmount() {
        return grossAmount;
    }

    BigDecimal getCommissionRateOrFixed() {
        return commissionRateOrFixed;
    }

    BigDecimal getCommissionAmount() {
        return commissionAmount;
    }

    CommissionSettlementStatus getSettlementStatus() {
        return settlementStatus;
    }

    void setSettlementStatus(CommissionSettlementStatus settlementStatus) {
        this.settlementStatus = settlementStatus;
    }

    Instant getSettledAt() {
        return settledAt;
    }

    void setSettledAt(Instant settledAt) {
        this.settledAt = settledAt;
    }

    UUID getSettledBy() {
        return settledBy;
    }

    void setSettledBy(UUID settledBy) {
        this.settledBy = settledBy;
    }

    String getNotes() {
        return notes;
    }

    void setNotes(String notes) {
        this.notes = notes;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
