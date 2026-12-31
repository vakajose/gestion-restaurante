package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface PlanDisciplineRepository extends JpaRepository<PlanDisciplineEntity, UUID> {

    List<PlanDisciplineEntity> findByTenantIdAndPlanIdInOrderByPriority(UUID tenantId, Collection<UUID> planIds);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("DELETE FROM PlanDisciplineEntity d WHERE d.tenantId = :tenantId AND d.planId = :planId")
    void deleteOfPlan(@Param("tenantId") UUID tenantId, @Param("planId") UUID planId);
}
