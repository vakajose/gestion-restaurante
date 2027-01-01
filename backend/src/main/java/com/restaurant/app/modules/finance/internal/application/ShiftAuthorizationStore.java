package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.internal.domain.AuthorizationStatus;
import com.restaurant.app.modules.finance.internal.domain.ShiftAuthorization;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: solicitudes guardadas. */
public interface ShiftAuthorizationStore {

    ShiftAuthorization save(ShiftAuthorization authorization);

    Optional<ShiftAuthorization> find(UUID tenantId, UUID id);

    Optional<ShiftAuthorization> findPendingFor(UUID tenantId, String type, UUID referenceId);

    List<ShiftAuthorization> listByShift(UUID tenantId, UUID cashShiftId, AuthorizationStatus status);

    /** Más recientes primero. */
    List<ShiftAuthorization> listByShiftAndType(UUID tenantId, UUID cashShiftId, String type);

    /** Más recientes primero; sucursal y estado son opcionales. */
    List<ShiftAuthorization> list(UUID tenantId, UUID branchId, String status);
}
