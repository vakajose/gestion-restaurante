package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import com.restaurant.app.modules.subscriptions.internal.disciplines.application.PlanDisciplineStore;
import com.restaurant.app.modules.subscriptions.internal.disciplines.domain.Allocation;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Component
class JpaPlanDisciplineStore implements PlanDisciplineStore {

    private static final String OPEN = "OPEN";
    private static final String REFERENTIAL = "REFERENTIAL";

    private final PlanDisciplineRepository repository;

    JpaPlanDisciplineStore(PlanDisciplineRepository repository) {
        this.repository = repository;
    }

    @Override
    public Map<UUID, List<Allocation>> findByPlans(UUID tenantId, Collection<UUID> planIds) {
        if (planIds.isEmpty()) {
            return Map.of();
        }
        return repository.findByTenantIdAndPlanIdInOrderByPriority(tenantId, planIds).stream()
            .collect(Collectors.groupingBy(e -> e.planId, LinkedHashMap::new, Collectors.mapping(
                e -> new Allocation(e.disciplineId, e.spaceId, REFERENTIAL.equals(e.scheduleMode), e.dailyLimit, e.weightPct),
                Collectors.toList())));
    }

    @Override
    public void replace(UUID tenantId, UUID planId, List<Allocation> allocations) {
        repository.deleteOfPlan(tenantId, planId);
        repository.saveAll(IntStream.range(0, allocations.size()).mapToObj(index -> {
            Allocation allocation = allocations.get(index);
            PlanDisciplineEntity entity = new PlanDisciplineEntity();
            entity.tenantId = tenantId;
            entity.planId = planId;
            entity.disciplineId = allocation.disciplineId();
            entity.spaceId = allocation.spaceId();
            entity.scheduleMode = allocation.referential() ? REFERENTIAL : OPEN;
            entity.dailyLimit = allocation.dailyLimit();
            entity.priority = index + 1;
            entity.weightPct = allocation.weightPct().setScale(2, java.math.RoundingMode.HALF_UP);
            return entity;
        }).toList());
    }
}
