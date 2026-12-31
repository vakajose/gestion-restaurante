package com.restaurant.app.modules.compensation.internal.application;

import com.restaurant.app.modules.compensation.internal.domain.HabitualSchedule;
import com.restaurant.app.modules.compensation.internal.domain.PlanDiscipline;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ContractSource {

    Map<UUID, List<PlanDiscipline>> planDisciplines(UUID tenantId, Collection<UUID> planIds);

    Map<UUID, List<HabitualSchedule>> habits(UUID tenantId, Collection<UUID> subscriptionIds);
}
