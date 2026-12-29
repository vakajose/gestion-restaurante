package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CustomerSubscriptionRepository extends JpaRepository<CustomerSubscription, UUID> {

    Optional<CustomerSubscription> findByIdAndTenantId(UUID id, UUID tenantId);

    List<CustomerSubscription> findByTenantIdOrderByEndDateAscCreatedAtDesc(UUID tenantId);

    List<CustomerSubscription> findByTenantIdAndCustomerIdOrderByEndDateDescCreatedAtDesc(UUID tenantId, UUID customerId);

    List<CustomerSubscription> findByTenantIdAndCustomerIdAndStatusInOrderByEndDateAsc(
        UUID tenantId,
        UUID customerId,
        Collection<SubscriptionStatus> statuses
    );

    Optional<CustomerSubscription> findByTenantIdAndSourceOrderItemId(UUID tenantId, UUID sourceOrderItemId);

    List<CustomerSubscription> findByTenantIdAndSourceOrderId(UUID tenantId, UUID sourceOrderId);

    boolean existsByTenantIdAndCustomerIdAndPlanId(UUID tenantId, UUID customerId, UUID planId);

    long countByTenantIdAndPlanIdAndStatusIn(UUID tenantId, UUID planId, Collection<SubscriptionStatus> statuses);

    @Query("""
        SELECT COUNT(cs)
        FROM CustomerSubscription cs
        JOIN MemberSubscriptionPlan p ON p.id = cs.planId
        WHERE cs.tenantId = :tenantId
          AND cs.branchId = :branchId
          AND cs.status IN :statuses
          AND p.branchScope = :scope
        """)
    long countActiveByBranchAndPlanScope(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("statuses") Collection<SubscriptionStatus> statuses,
        @Param("scope") BranchScope scope
    );
}
