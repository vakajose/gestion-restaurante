package com.restaurant.app.core.security;

import java.util.UUID;

/**
 * Evento publicado al crear, modificar o eliminar roles y permisos de un tenant
 * para invalidar la caché de permisos por rol en {@code AFTER_COMMIT}.
 */
public record RolePermissionsChangedEvent(UUID tenantId, String roleCode) {
}
