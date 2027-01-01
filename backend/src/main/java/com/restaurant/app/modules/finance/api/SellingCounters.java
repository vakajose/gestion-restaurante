package com.restaurant.app.modules.finance.api;

import java.util.Optional;
import java.util.UUID;

/** Desde qué mostrador propio vende un turno. Vacío: se vende desde el principal. */
public interface SellingCounters {

    Optional<UUID> ofShift(UUID tenantId, UUID shiftId);

    /** El del turno propio en curso de quien vende. */
    Optional<UUID> ofSeller(UUID tenantId, UUID branchId, UUID userId);
}
