package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.CatalogItemKind;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "membership_plan_triggers")
class SubscriptionPlanTrigger {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_source", nullable = false, length = 30)
    private TriggerSource triggerSource;

    @Column(name = "catalog_item_id")
    private UUID catalogItemId;

    @Enumerated(EnumType.STRING)
    @Column(name = "catalog_item_kind", length = 20)
    private CatalogItemKind catalogItemKind;

    @Column(name = "quantity_multiplier", nullable = false)
    private int quantityMultiplier = 1;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SubscriptionPlanTrigger() {
    }

    SubscriptionPlanTrigger(
        UUID tenantId,
        UUID planId,
        TriggerSource triggerSource,
        UUID catalogItemId,
        CatalogItemKind catalogItemKind,
        int quantityMultiplier,
        boolean isActive
    ) {
        this.tenantId = tenantId;
        this.planId = planId;
        this.triggerSource = triggerSource;
        this.catalogItemId = catalogItemId;
        this.catalogItemKind = catalogItemKind;
        this.quantityMultiplier = Math.max(1, quantityMultiplier);
        this.isActive = isActive;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    UUID getPlanId() { return planId; }
    TriggerSource getTriggerSource() { return triggerSource; }
    UUID getCatalogItemId() { return catalogItemId; }
    CatalogItemKind getCatalogItemKind() { return catalogItemKind; }
    int getQuantityMultiplier() { return quantityMultiplier; }
    boolean isActive() { return isActive; }
    void setActive(boolean active) { isActive = active; }
    Instant getCreatedAt() { return createdAt; }
}
