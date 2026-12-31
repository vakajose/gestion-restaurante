package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
class FinanceLifecycleContributor implements LifecycleDependencyContributor {

    private final CashShiftRepository cashShiftRepository;

    FinanceLifecycleContributor(CashShiftRepository cashShiftRepository) {
        this.cashShiftRepository = cashShiftRepository;
    }

    @Override
    public void contributeImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        if (tenantId == null || entityId == null) {
            return;
        }
        if (entityType == LifecycleEntityType.BRANCH && action == LifecycleAction.DISABLE) {
            List<CashShiftEntity> openShifts = cashShiftRepository
                .findByTenantIdAndBranchIdAndStatusInOrderByOpenedAtDesc(tenantId, entityId, CashShiftJpaStore.IN_COURSE);
            if (!openShifts.isEmpty()) {
                accumulator.addBlocker(
                    "OPEN_CASH_SHIFT",
                    "Existen " + openShifts.size()
                        + " turno(s) de caja abierto(s) en esta sucursal. Ciérralos antes de deshabilitarla."
                );
            }
        } else if (entityType == LifecycleEntityType.USER) {
            if (cashShiftRepository.existsByTenantIdAndOpenedByAndStatusIn(tenantId, entityId, CashShiftJpaStore.IN_COURSE)) {
                accumulator.addBlocker(
                    "OPEN_CASH_SHIFT",
                    "El usuario tiene un turno de caja abierto. Debe cerrar el turno antes de pausarlo o archivarlo."
                );
            }
        }
    }
}
