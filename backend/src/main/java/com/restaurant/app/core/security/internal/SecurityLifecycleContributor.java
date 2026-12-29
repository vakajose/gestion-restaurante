package com.restaurant.app.core.security.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.UserBranch;
import com.restaurant.app.core.security.UserBranchRepository;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
class SecurityLifecycleContributor implements LifecycleDependencyContributor {

    private final AppUserRepository appUserRepository;
    private final UserBranchRepository userBranchRepository;

    SecurityLifecycleContributor(
        AppUserRepository appUserRepository,
        UserBranchRepository userBranchRepository
    ) {
        this.appUserRepository = appUserRepository;
        this.userBranchRepository = userBranchRepository;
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
        Set<UUID> authorizedUserIds = userBranchRepository.findByTenantIdAndBranchId(tenantId, entityId).stream()
            .map(UserBranch::getUserId)
            .collect(Collectors.toCollection(LinkedHashSet::new));

        List<AppUser> assignedUsers = appUserRepository.findByTenantIdAndDeletedAtIsNull(tenantId).stream()
            .filter(AppUser::isActive)
            .filter(u -> entityId.equals(u.getBranchId()) || authorizedUserIds.contains(u.getId()))
            .toList();

        if (!assignedUsers.isEmpty()) {
            String sample = assignedUsers.stream()
                .limit(5)
                .map(u -> u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername())
                .collect(Collectors.joining(", "));
            String extra = assignedUsers.size() > 5 ? " y " + (assignedUsers.size() - 5) + " más" : "";
            accumulator.addWarning(
                "Hay " + assignedUsers.size() + " usuario(s) activo(s) asignados a esta sucursal: " + sample + extra + "."
            );
        }
    }
}
