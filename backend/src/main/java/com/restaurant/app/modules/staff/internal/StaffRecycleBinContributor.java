package com.restaurant.app.modules.staff.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class StaffRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(LifecycleEntityType.STAFF_MEMBER);

    private final StaffServiceImpl staffService;

    StaffRecycleBinContributor(StaffServiceImpl staffService) {
        this.staffService = staffService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.STAFF;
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
        return staffService.listArchived(tenantId).stream()
            .filter(s -> q.isEmpty()
                || (s.getFullName() != null && s.getFullName().toLowerCase(Locale.ROOT).contains(q))
                || (s.getDocumentNumber() != null && s.getDocumentNumber().toLowerCase(Locale.ROOT).contains(q))
                || (s.getSpecialtySummary() != null && s.getSpecialtySummary().toLowerCase(Locale.ROOT).contains(q)))
            .map(s -> {
                Optional<String> conflict = staffService.findRestoreConflictReason(tenantId, s.getId());
                return new RecycleBinItemDto(
                    RecycleBinModule.STAFF,
                    RecycleBinModule.STAFF.displayName(),
                    LifecycleEntityType.STAFF_MEMBER,
                    "Colaborador",
                    s.getId(),
                    s.getDocumentNumber(),
                    s.getFullName(),
                    s.getStaffCategory().displayName() + " · " + s.getEngagementType().displayName(),
                    s.getDeletedAt(),
                    s.getDeletedBy(),
                    null,
                    conflict.isEmpty(),
                    conflict.orElse(null)
                );
            })
            .toList();
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType != LifecycleEntityType.STAFF_MEMBER) {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Personal: " + entityType);
        }
        staffService.restoreStaffMember(tenantId, entityId);
    }
}
