package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
class CoachesRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(LifecycleEntityType.COACH);

    private final CoachServiceImpl coachService;

    CoachesRecycleBinContributor(CoachServiceImpl coachService) {
        this.coachService = coachService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.COACHES;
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
        return coachService.listArchived(tenantId).stream()
            .filter(c -> q.isEmpty()
                || (c.getFullName() != null && c.getFullName().toLowerCase(Locale.ROOT).contains(q))
                || (c.getSpecialty() != null && c.getSpecialty().toLowerCase(Locale.ROOT).contains(q)))
            .map(c -> new RecycleBinItemDto(
                RecycleBinModule.COACHES,
                RecycleBinModule.COACHES.displayName(),
                LifecycleEntityType.COACH,
                "Coach / Colaborador",
                c.getId(),
                c.getDocumentNumber(),
                c.getFullName(),
                c.getSpecialty() != null ? c.getSpecialty() : c.getScheduleMode().name(),
                c.getDeletedAt(),
                c.getDeletedBy(),
                null,
                true,
                null
            ))
            .toList();
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType != LifecycleEntityType.COACH) {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Coaches: " + entityType);
        }
        coachService.restoreCoach(tenantId, entityId);
    }
}
