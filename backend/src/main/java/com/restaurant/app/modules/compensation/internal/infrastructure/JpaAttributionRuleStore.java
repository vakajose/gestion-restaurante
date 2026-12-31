package com.restaurant.app.modules.compensation.internal.infrastructure;

import com.restaurant.app.modules.compensation.internal.application.AttributionRuleStore;
import com.restaurant.app.modules.compensation.internal.domain.AttributionRule;
import com.restaurant.app.modules.compensation.internal.domain.AttributionStep;
import com.restaurant.app.modules.compensation.internal.domain.OrderingMode;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
class JpaAttributionRuleStore implements AttributionRuleStore {

    private final AttributionRuleRepository repository;

    JpaAttributionRuleStore(AttributionRuleRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<AttributionRule> find(UUID tenantId, UUID branchId) {
        return repository.findByBranchIdAndTenantId(branchId, tenantId)
            .map(e -> new AttributionRule(
                Arrays.stream(e.chain.split(",")).map(AttributionStep::valueOf).toList(),
                OrderingMode.valueOf(e.orderingMode), e.preMinutes, e.postMinutes, e.allowCashier));
    }

    @Override
    public void save(UUID tenantId, UUID branchId, AttributionRule rule, UUID updatedBy) {
        AttributionRuleEntity entity = repository.findByBranchIdAndTenantId(branchId, tenantId)
            .orElseGet(AttributionRuleEntity::new);
        entity.branchId = branchId;
        entity.tenantId = tenantId;
        entity.chain = rule.chain().stream().map(Enum::name).collect(Collectors.joining(","));
        entity.orderingMode = rule.ordering().name();
        entity.preMinutes = rule.preMinutes();
        entity.postMinutes = rule.postMinutes();
        entity.allowCashier = rule.allowCashier();
        entity.updatedAt = Instant.now();
        entity.updatedBy = updatedBy;
        repository.save(entity);
    }
}
