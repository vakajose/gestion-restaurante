package com.restaurant.app.modules.compensation.internal.application;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ajustes manuales; la bitácora de puerta no se modifica. */
public interface OperatorAttributionStore {

    record Adjustment(List<UUID> disciplineIds, String notes) {
    }

    Map<UUID, Adjustment> find(UUID tenantId, Collection<UUID> attendanceIds);

    /** Sin disciplinas, el ingreso vuelve al cálculo automático. */
    void replace(UUID tenantId, UUID attendanceId, Adjustment adjustment, UUID attributedBy);
}
