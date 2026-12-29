package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface SubscriptionPlanTriggerRepository extends JpaRepository<SubscriptionPlanTrigger, UUID> {

    List<SubscriptionPlanTrigger> findByPlanIdAndTenantId(UUID planId, UUID tenantId);

    List<SubscriptionPlanTrigger> findByTenantIdAndPlanIdIn(UUID tenantId, Collection<UUID> planIds);

    List<SubscriptionPlanTrigger> findByTenantIdAndTriggerSourceAndIsActiveTrue(UUID tenantId, TriggerSource triggerSource);

    List<SubscriptionPlanTrigger> findByTenantIdAndTriggerSourceAndCatalogItemIdAndIsActiveTrue(
        UUID tenantId,
        TriggerSource triggerSource,
        UUID catalogItemId
    );

    void deleteByPlanIdAndTenantId(UUID planId, UUID tenantId);
}
