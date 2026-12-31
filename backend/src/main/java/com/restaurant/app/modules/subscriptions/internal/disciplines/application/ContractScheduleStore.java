package com.restaurant.app.modules.subscriptions.internal.disciplines.application;

import com.restaurant.app.modules.subscriptions.internal.disciplines.domain.Habit;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ContractScheduleStore {

    Map<UUID, List<Habit>> findByContracts(UUID tenantId, Collection<UUID> subscriptionIds);

    void replace(UUID tenantId, UUID subscriptionId, List<Habit> habits, UUID updatedBy);
}
