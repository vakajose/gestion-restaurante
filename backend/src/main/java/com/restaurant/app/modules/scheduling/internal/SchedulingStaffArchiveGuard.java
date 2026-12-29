package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.modules.staff.api.StaffArchiveGuard;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
class SchedulingStaffArchiveGuard implements StaffArchiveGuard {

    private final ShiftTemplateRepository templateRepository;

    SchedulingStaffArchiveGuard(ShiftTemplateRepository templateRepository) {
        this.templateRepository = templateRepository;
    }

    @Override
    public void contributeImpact(
        UUID tenantId,
        UUID staffMemberId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        List<ShiftTemplate> assignedTemplates = templateRepository.findByTenantIdAndDefaultStaffIdAndDeletedAtIsNull(
            tenantId,
            staffMemberId
        );
        if (assignedTemplates.isEmpty()) {
            return;
        }
        if (action == LifecycleAction.DISABLE) {
            accumulator.addWarning(
                "El colaborador es titular en " + assignedTemplates.size()
                    + " plantilla(s) de horario. Puedes registrar suplencias en Horarios y Turnos."
            );
            return;
        }
        if (action == LifecycleAction.DELETE) {
            accumulator.addBlocker(
                "ACTIVE_SHIFT_TEMPLATES",
                "No se puede archivar este colaborador porque figura como titular en "
                    + assignedTemplates.size()
                    + " plantilla(s) de turno. Reasigna o archiva dichas plantillas primero."
            );
            for (ShiftTemplate tpl : assignedTemplates) {
                String label = (tpl.getTitle() != null && !tpl.getTitle().isBlank())
                    ? tpl.getTitle()
                    : tpl.getStartTime() + " - " + tpl.getEndTime();
                accumulator.addStrictDependent(
                    "SHIFT_TEMPLATE",
                    tpl.getId(),
                    label,
                    "Plantilla de horario asignada al colaborador titular.",
                    "Reasignar otro colaborador titular o archivar la plantilla."
                );
            }
        }
    }
}
