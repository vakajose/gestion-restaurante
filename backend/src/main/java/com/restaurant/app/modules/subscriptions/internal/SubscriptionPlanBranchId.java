package com.restaurant.app.modules.subscriptions.internal;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

class SubscriptionPlanBranchId implements Serializable {

    private UUID planId;
    private UUID branchId;

    protected SubscriptionPlanBranchId() {
    }

    SubscriptionPlanBranchId(UUID planId, UUID branchId) {
        this.planId = planId;
        this.branchId = branchId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SubscriptionPlanBranchId that)) return false;
        return Objects.equals(planId, that.planId) && Objects.equals(branchId, that.branchId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(planId, branchId);
    }
}
