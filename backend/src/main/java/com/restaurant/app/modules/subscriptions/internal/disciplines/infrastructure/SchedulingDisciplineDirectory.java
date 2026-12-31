package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import com.restaurant.app.modules.scheduling.api.DisciplineDto;
import com.restaurant.app.modules.scheduling.api.SchedulingPublicApi;
import com.restaurant.app.modules.scheduling.api.SchedulingStatus;
import com.restaurant.app.modules.subscriptions.internal.disciplines.application.DisciplineDirectory;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
class SchedulingDisciplineDirectory implements DisciplineDirectory {

    private final SchedulingPublicApi scheduling;

    SchedulingDisciplineDirectory(SchedulingPublicApi scheduling) {
        this.scheduling = scheduling;
    }

    @Override
    public Map<UUID, UUID> activeDisciplineBranches(UUID tenantId) {
        Map<UUID, UUID> branches = new HashMap<>();
        for (DisciplineDto discipline : scheduling.listDisciplines(tenantId, null, SchedulingStatus.ACTIVE)) {
            branches.put(discipline.id(), discipline.branchId());
        }
        return branches;
    }
}
