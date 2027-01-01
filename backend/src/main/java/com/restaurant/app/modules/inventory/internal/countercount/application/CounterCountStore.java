package com.restaurant.app.modules.inventory.internal.countercount.application;

import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCount;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Puerto de salida: conteos guardados. */
public interface CounterCountStore {

    Optional<CounterCount> findByShift(UUID tenantId, UUID shiftId);

    List<CounterCount> findByShifts(UUID tenantId, Collection<UUID> shiftIds);

    Optional<CounterCount> latestConfirmed(UUID tenantId, UUID warehouseId);

    /** Conteos del mostrador sin confirmar o confirmados después del momento indicado. */
    List<CounterCount> followingOf(UUID tenantId, UUID warehouseId, Instant confirmedAt);

    /** Productos ya ajustados por un conteo confirmado después del momento indicado. */
    Set<UUID> settledAfter(UUID tenantId, UUID warehouseId, Instant confirmedAt);

    CounterCount save(CounterCount count);
}
