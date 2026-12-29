package com.restaurant.app.core.security.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.Role;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class SecurityRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(
        LifecycleEntityType.USER,
        LifecycleEntityType.ROLE
    );

    private final UserManagementServiceImpl userManagementService;
    private final RoleManagementServiceImpl roleManagementService;

    SecurityRecycleBinContributor(
        UserManagementServiceImpl userManagementService,
        RoleManagementServiceImpl roleManagementService
    ) {
        this.userManagementService = userManagementService;
        this.roleManagementService = roleManagementService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.SECURITY;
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

        if (typeFilter == null || typeFilter == LifecycleEntityType.USER) {
            for (AppUser u : userManagementService.listArchivedUsers(tenantId)) {
                String name = u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername();
                if (!q.isEmpty()
                    && !name.toLowerCase(Locale.ROOT).contains(q)
                    && !u.getUsername().toLowerCase(Locale.ROOT).contains(q)
                    && (u.getEmail() == null || !u.getEmail().toLowerCase(Locale.ROOT).contains(q))) {
                    continue;
                }
                Optional<String> conflict = userManagementService.findUserRestoreConflictReason(tenantId, u.getId());
                String context = u.getRole() + (u.getEmail() != null ? " · " + u.getEmail() : "");
                items.add(new RecycleBinItemDto(
                    RecycleBinModule.SECURITY,
                    RecycleBinModule.SECURITY.displayName(),
                    LifecycleEntityType.USER,
                    "Usuario",
                    u.getId(),
                    u.getUsername(),
                    name,
                    context,
                    u.getDeletedAt(),
                    u.getDeletedBy(),
                    null,
                    conflict.isEmpty(),
                    conflict.orElse(null)
                ));
            }
        }

        if (typeFilter == null || typeFilter == LifecycleEntityType.ROLE) {
            for (Role r : roleManagementService.listArchivedRoles(tenantId)) {
                if (!q.isEmpty()
                    && !r.getName().toLowerCase(Locale.ROOT).contains(q)
                    && !r.getCode().toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                Optional<String> conflict = roleManagementService.findRoleRestoreConflictReason(tenantId, r.getId());
                items.add(new RecycleBinItemDto(
                    RecycleBinModule.SECURITY,
                    RecycleBinModule.SECURITY.displayName(),
                    LifecycleEntityType.ROLE,
                    "Rol",
                    r.getId(),
                    r.getCode(),
                    r.getName(),
                    r.getDescription(),
                    r.getDeletedAt(),
                    r.getDeletedBy(),
                    null,
                    conflict.isEmpty(),
                    conflict.orElse(null)
                ));
            }
        }

        items.sort(Comparator.comparing(RecycleBinItemDto::deletedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return items;
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType == LifecycleEntityType.USER) {
            userManagementService.restoreUser(tenantId, entityId);
        } else if (entityType == LifecycleEntityType.ROLE) {
            roleManagementService.restoreRole(tenantId, entityId);
        } else {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Seguridad: " + entityType);
        }
    }
}
