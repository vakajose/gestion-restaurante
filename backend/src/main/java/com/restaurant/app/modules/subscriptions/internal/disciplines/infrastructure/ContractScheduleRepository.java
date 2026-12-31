package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface ContractScheduleRepository extends JpaRepository<ContractScheduleEntity, UUID> {

    List<ContractScheduleEntity> findByTenantIdAndSubscriptionIdInOrderByFrom(UUID tenantId, Collection<UUID> subscriptionIds);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ContractScheduleEntity s WHERE s.tenantId = :tenantId AND s.subscriptionId = :subscriptionId")
    void deleteOfContract(@Param("tenantId") UUID tenantId, @Param("subscriptionId") UUID subscriptionId);
}
