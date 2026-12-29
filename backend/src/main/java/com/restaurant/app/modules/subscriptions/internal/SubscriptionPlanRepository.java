package com.restaurant.app.modules.subscriptions.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository("memberSubscriptionPlanRepository")
interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, UUID> {

    List<SubscriptionPlan> findByTenantIdOrderBySelectionPriorityAscNameAsc(UUID tenantId);

    List<SubscriptionPlan> findByTenantIdAndDeletedAtIsNullOrderBySelectionPriorityAscNameAsc(UUID tenantId);

    List<SubscriptionPlan> findByTenantIdAndIsActiveOrderBySelectionPriorityAscNameAsc(UUID tenantId, boolean isActive);

    List<SubscriptionPlan> findByTenantIdAndIsActiveAndDeletedAtIsNullOrderBySelectionPriorityAscNameAsc(UUID tenantId, boolean isActive);

    Optional<SubscriptionPlan> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<SubscriptionPlan> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<SubscriptionPlan> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);
}
