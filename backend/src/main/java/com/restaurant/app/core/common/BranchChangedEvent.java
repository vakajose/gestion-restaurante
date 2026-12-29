package com.restaurant.app.core.common;

import java.util.UUID;

/**
 * Evento de dominio publicado cuando se crea, modifica o cambia el estado de una sucursal,
 * permitiendo invalidar cachés de pertenencia sucursal-tenant tras confirmar transacción.
 */
public record BranchChangedEvent(UUID tenantId, UUID branchId) {
}
