package com.restaurant.app.modules.staff.api;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;

import java.util.UUID;

/**
 * Puerto SPI implementado por módulos dependientes (scheduling, compensation)
 * para reportar bloqueos o advertencias antes de inactivar o archivar un colaborador.
 */
public interface StaffArchiveGuard {

    void contributeImpact(
        UUID tenantId,
        UUID staffMemberId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    );
}
