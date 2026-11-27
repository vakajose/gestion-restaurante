package com.restaurant.app.modules.subscriptions.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "membership_plan_branches")
@IdClass(SubscriptionPlanBranchId.class)
class SubscriptionPlanBranch {

    @Id
    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Id
    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    protected SubscriptionPlanBranch() {
    }

    SubscriptionPlanBranch(UUID planId, UUID tenantId, UUID branchId) {
        this.planId = planId;
        this.tenantId = tenantId;
        this.branchId = branchId;
    }

    UUID getPlanId() { return planId; }
    UUID getTenantId() { return tenantId; }
    UUID getBranchId() { return branchId; }
}
