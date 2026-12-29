package com.restaurant.app.modules.subscriptions.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "subscription_freezes")
class SubscriptionFreeze {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(name = "freeze_start_date", nullable = false)
    private LocalDate freezeStartDate;

    @Column(name = "freeze_end_date", nullable = false)
    private LocalDate freezeEndDate;

    @Column(name = "days_extended", nullable = false)
    private int daysExtended;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SubscriptionFreeze() {
    }

    SubscriptionFreeze(
        UUID tenantId,
        UUID subscriptionId,
        LocalDate freezeStartDate,
        LocalDate freezeEndDate,
        int daysExtended,
        String reason,
        UUID createdBy
    ) {
        this.tenantId = tenantId;
        this.subscriptionId = subscriptionId;
        this.freezeStartDate = freezeStartDate;
        this.freezeEndDate = freezeEndDate;
        this.daysExtended = daysExtended;
        this.reason = reason;
        this.createdBy = createdBy;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    UUID getSubscriptionId() { return subscriptionId; }
    LocalDate getFreezeStartDate() { return freezeStartDate; }
    LocalDate getFreezeEndDate() { return freezeEndDate; }
    int getDaysExtended() { return daysExtended; }
    String getReason() { return reason; }
    UUID getCreatedBy() { return createdBy; }
    Instant getCreatedAt() { return createdAt; }
}
