package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.internal.domain.CashShift;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: jornadas de la sucursal. */
public interface ServiceSessions {

    /** Une el turno a la jornada del día, que se crea si hace falta. */
    Optional<UUID> attach(CashShift shift, OpenShiftRequest request, boolean fullCatalogByDefault);

    List<BranchServiceSessionDto> list(UUID tenantId, UUID branchId, int limit);

    Optional<BranchServiceSessionDto> find(UUID tenantId, UUID sessionId);

    BranchServiceSessionDto configure(UUID tenantId, UUID userId, ConfigureServiceSessionRequest request);

    BranchServiceSessionDto close(UUID tenantId, UUID sessionId);
}
