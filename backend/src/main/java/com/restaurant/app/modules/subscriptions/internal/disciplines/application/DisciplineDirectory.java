package com.restaurant.app.modules.subscriptions.internal.disciplines.application;

import java.util.Map;
import java.util.UUID;

public interface DisciplineDirectory {

    /** Disciplinas activas de la empresa con su sucursal propia; las comunes llevan valor vacío. */
    Map<UUID, UUID> activeDisciplineBranches(UUID tenantId);
}
