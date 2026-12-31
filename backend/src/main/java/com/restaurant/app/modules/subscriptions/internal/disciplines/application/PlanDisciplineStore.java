package com.restaurant.app.modules.subscriptions.internal.disciplines.application;

import com.restaurant.app.modules.subscriptions.internal.disciplines.domain.Allocation;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface PlanDisciplineStore {

    /** Por plan, en orden de prioridad. */
    Map<UUID, List<Allocation>> findByPlans(UUID tenantId, Collection<UUID> planIds);

    void replace(UUID tenantId, UUID planId, List<Allocation> allocations);
}
