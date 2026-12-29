package com.restaurant.app.core.security.api;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Puerto SPI consumido por {@code core.security} para acotar el catálogo de permisos
 * asignables a los recursos de los programas efectivos de cada empresa (TASK-914)
 * e intersecar permisos efectivos en autenticación/refresh (TASK-1047).
 */
public interface TenantEffectivePermissionsPort {

    Optional<Set<String>> resolveAllowedPermissionsForTenant(UUID tenantId);

    default Set<String> filterEffectivePermissions(UUID tenantId, Set<String> rolePermissions) {
        if (rolePermissions == null || rolePermissions.isEmpty()) {
            return Set.of();
        }
        return resolveAllowedPermissionsForTenant(tenantId)
            .map(allowed -> rolePermissions.stream()
                .filter(allowed::contains)
                .collect(Collectors.toUnmodifiableSet()))
            .orElseGet(() -> Set.copyOf(rolePermissions));
    }
}
