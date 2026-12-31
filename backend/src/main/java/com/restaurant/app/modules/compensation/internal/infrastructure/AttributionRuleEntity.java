package com.restaurant.app.modules.compensation.internal.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "compensation_attribution_rules")
class AttributionRuleEntity {

    @Id
    @Column(name = "branch_id")
    UUID branchId;

    @Column(name = "tenant_id", nullable = false)
    UUID tenantId;

    @Column(name = "chain", nullable = false, length = 100)
    String chain;

    @Column(name = "ordering_mode", nullable = false, length = 30)
    String orderingMode;

    @Column(name = "pre_minutes", nullable = false)
    int preMinutes;

    @Column(name = "post_minutes")
    Integer postMinutes;

    @Column(name = "allow_cashier", nullable = false)
    boolean allowCashier;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    @Column(name = "updated_by")
    UUID updatedBy;
}
