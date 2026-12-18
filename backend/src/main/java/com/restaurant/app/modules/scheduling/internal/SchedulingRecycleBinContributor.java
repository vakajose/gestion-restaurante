package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
class SchedulingRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(
        LifecycleEntityType.DISCIPLINE,
        LifecycleEntityType.SCHEDULE_SPACE,
        LifecycleEntityType.SHIFT_TEMPLATE
    );

    private final SchedulingServiceImpl schedulingService;

    SchedulingRecycleBinContributor(SchedulingServiceImpl schedulingService) {
        this.schedulingService = schedulingService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.SCHEDULING;
    }

    @Override
    public Set<LifecycleEntityType> supportedTypes() {
        return SUPPORTED_TYPES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecycleBinItemDto> listArchived(UUID tenantId, LifecycleEntityType typeFilter, String query) {
        if (typeFilter != null && !SUPPORTED_TYPES.contains(typeFilter)) {
            return List.of();
        }
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<RecycleBinItemDto> items = new ArrayList<>();

        if (typeFilter == null || typeFilter == LifecycleEntityType.DISCIPLINE) {
            schedulingService.listArchivedDisciplines(tenantId).stream()
                .filter(d -> q.isEmpty()
                    || (d.getName() != null && d.getName().toLowerCase(Locale.ROOT).contains(q))
                    || (d.getCode() != null && d.getCode().toLowerCase(Locale.ROOT).contains(q)))
                .map(d -> new RecycleBinItemDto(
                    RecycleBinModule.SCHEDULING,
                    RecycleBinModule.SCHEDULING.displayName(),
                    LifecycleEntityType.DISCIPLINE,
                    "Disciplina / Área",
                    d.getId(),
                    d.getCode(),
                    d.getName(),
                    d.getDisciplineMode().displayName(),
                    d.getDeletedAt(),
                    d.getDeletedBy(),
                    null,
                    true,
                    null
                ))
                .forEach(items::add);
        }

        if (typeFilter == null || typeFilter == LifecycleEntityType.SCHEDULE_SPACE) {
            schedulingService.listArchivedSpaces(tenantId).stream()
                .filter(s -> q.isEmpty()
                    || (s.getName() != null && s.getName().toLowerCase(Locale.ROOT).contains(q)))
                .map(s -> new RecycleBinItemDto(
                    RecycleBinModule.SCHEDULING,
                    RecycleBinModule.SCHEDULING.displayName(),
                    LifecycleEntityType.SCHEDULE_SPACE,
                    "Salón / Espacio",
                    s.getId(),
                    null,
                    s.getName(),
                    s.getCapacity() != null ? "Capacidad: " + s.getCapacity() : "Sin límite de aforo",
                    s.getDeletedAt(),
                    s.getDeletedBy(),
                    null,
                    true,
                    null
                ))
                .forEach(items::add);
        }

        if (typeFilter == null || typeFilter == LifecycleEntityType.SHIFT_TEMPLATE) {
            schedulingService.listArchivedTemplates(tenantId).stream()
                .filter(t -> q.isEmpty()
                    || (t.getTitle() != null && t.getTitle().toLowerCase(Locale.ROOT).contains(q)))
                .map(t -> new RecycleBinItemDto(
                    RecycleBinModule.SCHEDULING,
                    RecycleBinModule.SCHEDULING.displayName(),
                    LifecycleEntityType.SHIFT_TEMPLATE,
                    "Plantilla de Turno",
                    t.getId(),
                    null,
                    t.getTitle() != null && !t.getTitle().isBlank() ? t.getTitle() : "Turno " + t.getStartTime() + "-" + t.getEndTime(),
                    String.join(", ", ScheduleCalendarProjector.decodeDayLabels(t.getDaysOfWeekMask()))
                        + " · " + t.getStartTime() + " - " + t.getEndTime(),
                    t.getDeletedAt(),
                    t.getDeletedBy(),
                    null,
                    true,
                    null
                ))
                .forEach(items::add);
        }

        return List.copyOf(items);
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        switch (entityType) {
            case DISCIPLINE -> schedulingService.restoreDiscipline(tenantId, entityId);
            case SCHEDULE_SPACE -> schedulingService.restoreSpace(tenantId, entityId);
            case SHIFT_TEMPLATE -> schedulingService.restoreTemplate(tenantId, entityId);
            default -> throw new IllegalArgumentException("Tipo no soportado en Papelera de Horarios y Turnos: " + entityType);
        }
    }
}
