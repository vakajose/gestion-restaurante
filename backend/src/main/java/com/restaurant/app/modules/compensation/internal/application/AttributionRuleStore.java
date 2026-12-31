package com.restaurant.app.modules.compensation.internal.application;

import com.restaurant.app.modules.compensation.internal.domain.AttributionRule;

import java.util.Optional;
import java.util.UUID;

public interface AttributionRuleStore {

    Optional<AttributionRule> find(UUID tenantId, UUID branchId);

    void save(UUID tenantId, UUID branchId, AttributionRule rule, UUID updatedBy);
}
