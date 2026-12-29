package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "customer_subscriptions")
class CustomerSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "source_order_id")
    private UUID sourceOrderId;

    @Column(name = "source_order_item_id")
    private UUID sourceOrderItemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "initial_sessions")
    private Integer initialSessions;

    @Column(name = "remaining_sessions")
    private Integer remainingSessions;

    @Column(name = "used_count", nullable = false)
    private int usedCount = 0;

    @Column(name = "paid_amount", precision = 12, scale = 2)
    private BigDecimal paidAmount;

    @Column(name = "billing_days_basis")
    private Integer billingDaysBasis;

    @Column(name = "cancelled_reason", length = 200)
    private String cancelledReason;

    @Column(name = "cancelled_by")
    private UUID cancelledBy;

    @Column(name = "cancelled_authorized_by")
    private UUID cancelledAuthorizedBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CustomerSubscription() {
    }

    CustomerSubscription(
        UUID tenantId,
        UUID branchId,
        UUID customerId,
        UUID planId,
        SubscriptionStatus status,
        LocalDate startDate,
        LocalDate endDate
    ) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.customerId = customerId;
        this.planId = planId;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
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
    UUID getCustomerId() { return customerId; }
    UUID getPlanId() { return planId; }
    UUID getSourceOrderId() { return sourceOrderId; }
    void setSourceOrderId(UUID sourceOrderId) { this.sourceOrderId = sourceOrderId; }
    UUID getSourceOrderItemId() { return sourceOrderItemId; }
    void setSourceOrderItemId(UUID sourceOrderItemId) { this.sourceOrderItemId = sourceOrderItemId; }
    SubscriptionStatus getStatus() { return status; }
    void setStatus(SubscriptionStatus status) { this.status = status; }
    LocalDate getStartDate() { return startDate; }
    void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    LocalDate getEndDate() { return endDate; }
    void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    Integer getInitialSessions() { return initialSessions; }
    void setInitialSessions(Integer initialSessions) { this.initialSessions = initialSessions; }
    Integer getRemainingSessions() { return remainingSessions; }
    void setRemainingSessions(Integer remainingSessions) { this.remainingSessions = remainingSessions; }
    int getUsedCount() { return usedCount; }
    void setUsedCount(int usedCount) { this.usedCount = usedCount; }
    BigDecimal getPaidAmount() { return paidAmount; }
    void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    Integer getBillingDaysBasis() { return billingDaysBasis; }
    void setBillingDaysBasis(Integer billingDaysBasis) { this.billingDaysBasis = billingDaysBasis; }
    String getCancelledReason() { return cancelledReason; }
    void setCancelledReason(String cancelledReason) { this.cancelledReason = cancelledReason; }
    UUID getCancelledBy() { return cancelledBy; }
    void setCancelledBy(UUID cancelledBy) { this.cancelledBy = cancelledBy; }
    UUID getCancelledAuthorizedBy() { return cancelledAuthorizedBy; }
    void setCancelledAuthorizedBy(UUID cancelledAuthorizedBy) { this.cancelledAuthorizedBy = cancelledAuthorizedBy; }
    Instant getCancelledAt() { return cancelledAt; }
    void setCancelledAt(Instant cancelledAt) { this.cancelledAt = cancelledAt; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }
}
