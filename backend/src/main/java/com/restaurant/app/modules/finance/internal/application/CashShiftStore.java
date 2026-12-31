package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.internal.domain.CashShift;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: turnos guardados. Las listas vienen de la apertura más reciente a la más antigua. */
public interface CashShiftStore {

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

    CashShift save(CashShift shift);

    Optional<CashShift> find(UUID tenantId, UUID shiftId);

    /** Falla si hay más de un turno abierto. */
    Optional<CashShift> findSingleOpen(UUID tenantId, UUID branchId);

    Optional<CashShift> findSingleOpenOf(UUID tenantId, UUID branchId, UUID openedBy);

    Optional<CashShift> findLatestOpen(UUID tenantId, UUID branchId);

    Optional<CashShift> findLatestOpenOf(UUID tenantId, UUID branchId, UUID openedBy);

    List<CashShift> listOpen(UUID tenantId, UUID branchId);

    /** Toda la empresa cuando no se indica sucursal. */
    List<CashShift> list(UUID tenantId, UUID branchId);

    List<CashShift> search(HistoryFilter filter);

    /** Turnos ya cerrados que la persona abrió o cerró, del cierre más reciente al más antiguo. */
    PagedResult<CashShift> listClosedOperatedBy(UUID tenantId, UUID userId, int page, int size);

    List<CashShift> listByServiceSession(UUID tenantId, UUID sessionId);

    List<CashShift> listByServiceSessions(UUID tenantId, UUID branchId, Collection<UUID> sessionIds);

    boolean hasOpenInServiceSession(UUID tenantId, UUID sessionId);
}
