package com.restaurant.app.modules.finance.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Cuadre de mostrador de un turno. Caja define el puerto e Inventario lo implementa: Caja nunca conoce el
 * inventario. Todas las operaciones se pueden llamar sobre turnos sin mostrador y no hacen nada.
 */
public interface CounterReconciliationPort {

    /** Empieza el cuadre de un turno recién abierto; falso si no aplica. {@code counterId} nulo: el principal. */
    boolean shiftOpened(UUID tenantId, UUID branchId, UUID shiftId, UUID counterId);

    /** Exige el conteo completo y fija lo esperado. */
    void confirmCount(UUID tenantId, UUID shiftId);

    /** Al cancelar el cierre se descarta el conteo, no la verificación de apertura. */
    void discardCount(UUID tenantId, UUID shiftId);

    void returnCount(UUID tenantId, UUID shiftId);

    /** Ajusta el inventario con las diferencias; repetirlo no ajusta de nuevo. */
    void settle(UUID tenantId, UUID shiftId, UUID userId);

    /** Solo los turnos con cuadre de mostrador. */
    Map<UUID, CounterSummaryDto> summaries(UUID tenantId, Collection<UUID> shiftIds);
}
