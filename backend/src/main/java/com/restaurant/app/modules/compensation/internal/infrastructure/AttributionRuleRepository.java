package com.restaurant.app.modules.compensation.internal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface AttributionRuleRepository extends JpaRepository<AttributionRuleEntity, UUID> {

    Optional<AttributionRuleEntity> findByBranchIdAndTenantId(UUID branchId, UUID tenantId);
}
