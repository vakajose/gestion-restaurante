package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.ShiftEvent;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: turnos guardados. Las listas vienen de la apertura más reciente a la más antigua. */
public interface CashShiftStore {

    /** El mostrador propio del último turno de esa persona en la sucursal. */
    Optional<UUID> lastCounterOf(UUID tenantId, UUID branchId, UUID userId);

    /** Filtros opcionales, salvo la empresa y el límite. */
    record HistoryFilter(
        UUID tenantId,
        UUID branchId,
        UUID operatedBy,
        UUID openedBy,
        Instant from,
        Instant to,
        String status,
        String discrepancy,
        int limit
    ) {}

    /** Guarda también los hechos nuevos del historial. */
    CashShift save(CashShift shift);

    Optional<CashShift> find(UUID tenantId, UUID shiftId);

    /** Bloquea el turno hasta terminar la transacción y lo lee actualizado. */
    Optional<CashShift> lock(UUID tenantId, UUID shiftId);

    /** Turnos abiertos o en cierre. */
    List<CashShift> listInCourse(UUID tenantId, UUID branchId);

    /** Toda la empresa cuando no se indica sucursal. */
    List<CashShift> list(UUID tenantId, UUID branchId);

    List<CashShift> search(HistoryFilter filter);

    /** Turnos ya cerrados que la persona abrió, operó o cerró, del cierre más reciente al más antiguo. */
    PagedResult<CashShift> listClosedOperatedBy(UUID tenantId, UUID userId, int page, int size);

    List<CashShift> listByServiceSession(UUID tenantId, UUID sessionId);

    List<CashShift> listByServiceSessions(UUID tenantId, UUID branchId, Collection<UUID> sessionIds);

    /** Del hecho más antiguo al más reciente. */
    List<ShiftEvent> history(UUID tenantId, UUID shiftId);
}
