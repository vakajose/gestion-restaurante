package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.modules.compensation.api.SettlementStatus;
import com.restaurant.app.modules.staff.api.StaffArchiveGuard;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
class CompensationStaffArchiveGuard implements StaffArchiveGuard {

    private static final Set<SettlementStatus> BLOCKING_STATUSES = EnumSet.of(
        SettlementStatus.DRAFT,
        SettlementStatus.APPROVED
    );

    private final StaffSettlementBatchRepository batchRepository;

    CompensationStaffArchiveGuard(StaffSettlementBatchRepository batchRepository) {
        this.batchRepository = batchRepository;
    }

    @Override
    public void contributeImpact(
        UUID tenantId,
        UUID staffMemberId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        long pendingBatches = batchRepository.countByTenantIdAndStaffMemberIdAndStatusIn(
            tenantId,
            staffMemberId,
            BLOCKING_STATUSES
        );
        if (pendingBatches == 0) {
            if (action == LifecycleAction.DELETE) {
                accumulator.addWarning("Los cortes históricos pagados o anulados se conservarán para auditoría.");
            }
            return;
        }
        if (action == LifecycleAction.DISABLE) {
            accumulator.addWarning(
                "El colaborador tiene " + pendingBatches + " corte(s) de pago en borrador o aprobados pendientes de cierre."
            );
            return;
        }
        if (action == LifecycleAction.DELETE) {
            accumulator.addBlocker(
                "PENDING_SETTLEMENTS",
                "No se puede archivar al colaborador porque tiene " + pendingBatches
                    + " corte(s) de pago en estado Borrador o Aprobado. Págalos o anúlalos antes de archivar."
            );
        }
    }
}
