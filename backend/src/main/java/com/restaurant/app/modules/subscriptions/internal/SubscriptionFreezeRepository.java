package com.restaurant.app.modules.subscriptions.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface SubscriptionFreezeRepository extends JpaRepository<SubscriptionFreeze, UUID> {

    List<SubscriptionFreeze> findByTenantIdAndSubscriptionIdInOrderByCreatedAtDesc(UUID tenantId, Collection<UUID> subscriptionIds);

    List<SubscriptionFreeze> findByTenantIdAndSubscriptionIdOrderByCreatedAtDesc(UUID tenantId, UUID subscriptionId);
}
