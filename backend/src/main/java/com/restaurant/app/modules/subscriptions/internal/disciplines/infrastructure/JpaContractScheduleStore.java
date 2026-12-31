package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import com.restaurant.app.modules.subscriptions.internal.disciplines.application.ContractScheduleStore;
import com.restaurant.app.modules.subscriptions.internal.disciplines.domain.Habit;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
class JpaContractScheduleStore implements ContractScheduleStore {

    private final ContractScheduleRepository repository;

    JpaContractScheduleStore(ContractScheduleRepository repository) {
        this.repository = repository;
    }

    @Override
    public Map<UUID, List<Habit>> findByContracts(UUID tenantId, Collection<UUID> subscriptionIds) {
        if (subscriptionIds.isEmpty()) {
            return Map.of();
        }
        return repository.findByTenantIdAndSubscriptionIdInOrderByFrom(tenantId, subscriptionIds).stream()
            .collect(Collectors.groupingBy(e -> e.subscriptionId, LinkedHashMap::new, Collectors.mapping(
                e -> new Habit(e.disciplineId, e.shiftTemplateId, e.from, e.to, e.daysMask, e.spaceId),
                Collectors.toList())));
    }

    @Override
    public void replace(UUID tenantId, UUID subscriptionId, List<Habit> habits, UUID updatedBy) {
        repository.deleteOfContract(tenantId, subscriptionId);
        repository.saveAll(habits.stream().map(habit -> {
            ContractScheduleEntity entity = new ContractScheduleEntity();
            entity.tenantId = tenantId;
            entity.subscriptionId = subscriptionId;
            entity.disciplineId = habit.disciplineId();
            entity.shiftTemplateId = habit.shiftTemplateId();
            entity.from = habit.from();
            entity.to = habit.to();
            entity.daysMask = habit.daysMask();
            entity.spaceId = habit.spaceId();
            entity.updatedBy = updatedBy;
            return entity;
        }).toList());
    }
}
