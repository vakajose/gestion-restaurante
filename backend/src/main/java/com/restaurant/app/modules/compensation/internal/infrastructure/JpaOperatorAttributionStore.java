package com.restaurant.app.modules.compensation.internal.infrastructure;

import com.restaurant.app.modules.compensation.internal.application.OperatorAttributionStore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
class JpaOperatorAttributionStore implements OperatorAttributionStore {

    private final OperatorAttributionRepository repository;

    JpaOperatorAttributionStore(OperatorAttributionRepository repository) {
        this.repository = repository;
    }

    @Override
    public Map<UUID, Adjustment> find(UUID tenantId, Collection<UUID> attendanceIds) {
        if (attendanceIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Adjustment> result = new HashMap<>();
        for (OperatorAttributionEntity row : repository.findByTenantIdAndAttendanceIdInOrderByAttributedAt(tenantId, attendanceIds)) {
            List<UUID> disciplines = new ArrayList<>(result.containsKey(row.attendanceId)
                ? result.get(row.attendanceId).disciplineIds() : List.of());
            disciplines.add(row.disciplineId);
            result.put(row.attendanceId, new Adjustment(List.copyOf(disciplines), row.notes));
        }
        return result;
    }

    @Override
    public void replace(UUID tenantId, UUID attendanceId, Adjustment adjustment, UUID attributedBy) {
        repository.deleteOfVisit(tenantId, attendanceId);
        repository.saveAll(adjustment.disciplineIds().stream().map(disciplineId -> {
            OperatorAttributionEntity entity = new OperatorAttributionEntity();
            entity.tenantId = tenantId;
            entity.attendanceId = attendanceId;
            entity.disciplineId = disciplineId;
            entity.attributedBy = attributedBy;
            entity.notes = adjustment.notes();
            return entity;
        }).toList());
    }
}
