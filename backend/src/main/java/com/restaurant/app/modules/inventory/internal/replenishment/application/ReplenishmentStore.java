package com.restaurant.app.modules.inventory.internal.replenishment.application;

import com.restaurant.app.modules.inventory.internal.replenishment.domain.ReplenishmentRun;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: configuración diaria por mostrador y lo hecho en cada jornada. */
public interface ReplenishmentStore {

    Map<UUID, BigDecimal> targetsOf(UUID tenantId, UUID counterId);

    void replaceTargets(UUID tenantId, UUID branchId, UUID counterId, Map<UUID, BigDecimal> targets);

    Optional<ReplenishmentRun> runOf(UUID tenantId, UUID serviceSessionId);

    void save(ReplenishmentRun run);
}
