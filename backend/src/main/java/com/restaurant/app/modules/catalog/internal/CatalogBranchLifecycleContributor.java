package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
class CatalogBranchLifecycleContributor implements LifecycleDependencyContributor {

    private final BranchServiceSessionRepository branchServiceSessionRepository;

    CatalogBranchLifecycleContributor(BranchServiceSessionRepository branchServiceSessionRepository) {
        this.branchServiceSessionRepository = branchServiceSessionRepository;
    }

    @Override
    public void contributeImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        if (tenantId == null || entityId == null || entityType != LifecycleEntityType.BRANCH || action != LifecycleAction.DISABLE) {
            return;
        }
        branchServiceSessionRepository.findOpenSessionByBranch(tenantId, entityId).ifPresent(session ->
            accumulator.addBlocker(
                "OPEN_SERVICE_SESSION",
                "Existe una sesión de servicio abierta (" + session.getStatus() + ") en esta sucursal. Ciérrala antes de deshabilitarla."
            )
        );
    }
}
