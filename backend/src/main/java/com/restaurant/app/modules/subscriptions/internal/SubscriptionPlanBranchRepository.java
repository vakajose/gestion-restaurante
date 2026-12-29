package com.restaurant.app.modules.subscriptions.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface SubscriptionPlanBranchRepository extends JpaRepository<SubscriptionPlanBranch, SubscriptionPlanBranchId> {

    List<SubscriptionPlanBranch> findByPlanIdAndTenantId(UUID planId, UUID tenantId);

    List<SubscriptionPlanBranch> findByTenantIdAndPlanIdIn(UUID tenantId, Collection<UUID> planIds);

    void deleteByPlanIdAndTenantId(UUID planId, UUID tenantId);
}
