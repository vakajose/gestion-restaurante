package com.restaurant.app.modules.compensation.internal.infrastructure;

import com.restaurant.app.modules.compensation.internal.application.ContractSource;
import com.restaurant.app.modules.compensation.internal.domain.HabitualSchedule;
import com.restaurant.app.modules.compensation.internal.domain.PlanDiscipline;
import com.restaurant.app.modules.subscriptions.api.ContractDisciplinesApi;
import com.restaurant.app.modules.subscriptions.api.ContractScheduleDto;
import com.restaurant.app.modules.subscriptions.api.DisciplineScheduleMode;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
class SubscriptionContracts implements ContractSource {

    private final ContractDisciplinesApi contracts;

    SubscriptionContracts(ContractDisciplinesApi contracts) {
        this.contracts = contracts;
    }

    @Override
    public Map<UUID, List<PlanDiscipline>> planDisciplines(UUID tenantId, Collection<UUID> planIds) {
        return contracts.planDisciplines(tenantId, planIds).entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().stream()
                .map(d -> new PlanDiscipline(d.disciplineId(), d.scheduleMode() == DisciplineScheduleMode.REFERENTIAL,
                    d.dailyLimit(), d.priority(), d.revenueWeightPct()))
                .toList()));
    }

    @Override
    public Map<UUID, List<HabitualSchedule>> habits(UUID tenantId, Collection<UUID> subscriptionIds) {
        return contracts.contractSchedules(tenantId, subscriptionIds).entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey,
                entry -> entry.getValue().stream().map(SubscriptionContracts::toHabit).toList()));
    }

    private static HabitualSchedule toHabit(ContractScheduleDto schedule) {
        return new HabitualSchedule(
            schedule.disciplineId(), schedule.shiftTemplateId(), schedule.from(), schedule.to(),
            schedule.daysOfWeek().stream().map(SubscriptionContracts::toDay).collect(Collectors.toSet()));
    }

    private static DayOfWeek toDay(String code) {
        return Arrays.stream(DayOfWeek.values()).filter(day -> day.name().startsWith(code)).findFirst().orElseThrow();
    }
}
