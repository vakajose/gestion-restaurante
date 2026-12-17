package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.SettlementItemType;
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
@Table(name = "staff_settlement_items")
class StaffSettlementItem {

    @Id
    private UUID id;

    @Column(name = "settlement_batch_id", nullable = false)
    private UUID settlementBatchId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 30)
    private SettlementItemType itemType = SettlementItemType.SHIFT_EVALUATION;

    @Column(name = "shift_date", nullable = false)
    private LocalDate shiftDate;

    @Column(name = "discipline_name", length = 140)
    private String disciplineName;

    @Column(name = "time_range_label", length = 40)
    private String timeRangeLabel;

    @Column(name = "hours_worked", nullable = false, precision = 8, scale = 2)
    private BigDecimal hoursWorked = BigDecimal.ZERO;

    @Column(name = "valid_attendances", nullable = false)
    private int validAttendances;

    @Column(name = "unique_customers", nullable = false)
    private int uniqueCustomers;

    @Column(name = "overlap_warning", nullable = false)
    private boolean overlapWarning;

    @Column(name = "suggested_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal suggestedAmount = BigDecimal.ZERO;

    @Column(name = "final_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal finalAmount = BigDecimal.ZERO;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StaffSettlementItem() {
    }

    StaffSettlementItem(
        UUID id,
        UUID settlementBatchId,
        UUID tenantId,
        SettlementItemType itemType,
        LocalDate shiftDate,
        String disciplineName,
        String timeRangeLabel,
        BigDecimal hoursWorked,
        int validAttendances,
        int uniqueCustomers,
        boolean overlapWarning,
        BigDecimal suggestedAmount,
        BigDecimal finalAmount,
        String notes
    ) {
        this.id = id;
        this.settlementBatchId = settlementBatchId;
        this.tenantId = tenantId;
        this.itemType = itemType;
        this.shiftDate = shiftDate;
        this.disciplineName = disciplineName;
        this.timeRangeLabel = timeRangeLabel;
        this.hoursWorked = hoursWorked;
        this.validAttendances = validAttendances;
        this.uniqueCustomers = uniqueCustomers;
        this.overlapWarning = overlapWarning;
        this.suggestedAmount = suggestedAmount;
        this.finalAmount = finalAmount;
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

    UUID getId() { return id; }
    UUID getSettlementBatchId() { return settlementBatchId; }
    UUID getTenantId() { return tenantId; }
    SettlementItemType getItemType() { return itemType; }
    LocalDate getShiftDate() { return shiftDate; }
    String getDisciplineName() { return disciplineName; }
    String getTimeRangeLabel() { return timeRangeLabel; }
    BigDecimal getHoursWorked() { return hoursWorked; }
    int getValidAttendances() { return validAttendances; }
    int getUniqueCustomers() { return uniqueCustomers; }
    boolean isOverlapWarning() { return overlapWarning; }
    BigDecimal getSuggestedAmount() { return suggestedAmount; }
    BigDecimal getFinalAmount() { return finalAmount; }
    String getNotes() { return notes; }
    Instant getCreatedAt() { return createdAt; }
}
