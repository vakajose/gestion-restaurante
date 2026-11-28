package com.restaurant.app.core.security.api;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Puerto SPI consumido por {@code core.security} para acotar el catálogo de permisos
 * asignables a los recursos de los programas efectivos de cada empresa (TASK-914).
 */
public interface TenantEffectivePermissionsPort {

    Optional<Set<String>> resolveAllowedPermissionsForTenant(UUID tenantId);
}
