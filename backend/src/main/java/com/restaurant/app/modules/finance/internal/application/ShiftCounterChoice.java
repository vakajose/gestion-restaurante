package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.SalesCounterDirectory;
import com.restaurant.app.modules.finance.api.ShiftCounterOptionsDto;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.OwnCounters;
import com.restaurant.app.modules.finance.internal.domain.SharingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Qué mostrador toma un turno propio al abrirse. */
@Component
class ShiftCounterChoice {

    private final ObjectProvider<SalesCounterDirectory> directory;
    private final CashShiftStore shifts;
    private final UserDirectory users;

    ShiftCounterChoice(ObjectProvider<SalesCounterDirectory> directory, CashShiftStore shifts, UserDirectory users) {
        this.directory = directory;
        this.shifts = shifts;
        this.users = users;
    }

    /** Vacío cuando el turno no tiene puesto propio. */
    Optional<UUID> assign(UUID tenantId, UUID branchId, UUID userId, SharingMode mode, UUID requested) {
        List<UUID> counters = ids(counters(tenantId, branchId));
        if (!OwnCounters.selectable(mode, counters.size())) {
            return Optional.empty();
        }
        Map<UUID, UUID> busy = busy(tenantId, branchId, counters);
        return Optional.of(OwnCounters.choose(counters, busy.keySet(), requested, lastOf(tenantId, branchId, userId)));
    }

    ShiftCounterOptionsDto options(UUID tenantId, UUID branchId, UUID userId, SharingMode mode) {
        List<SalesCounterDirectory.Counter> found = counters(tenantId, branchId);
        List<UUID> counters = ids(found);
        if (!OwnCounters.selectable(mode, counters.size())) {
            return new ShiftCounterOptionsDto(false, null, List.of());
        }
        Map<UUID, UUID> busy = busy(tenantId, branchId, counters);
        return new ShiftCounterOptionsDto(
            true,
            OwnCounters.suggest(counters, busy.keySet(), lastOf(tenantId, branchId, userId)).orElse(null),
            found.stream()
                .map(counter -> new ShiftCounterOptionsDto.Option(
                    counter.id(),
                    counter.name(),
                    busy.containsKey(counter.id()),
                    busy.containsKey(counter.id()) ? users.nameOf(busy.get(counter.id())).orElse(null) : null))
                .toList());
    }

    private List<SalesCounterDirectory.Counter> counters(UUID tenantId, UUID branchId) {
        SalesCounterDirectory port = directory.getIfAvailable();
        return port == null ? List.of() : port.activeCounters(tenantId, branchId);
    }

    private static List<UUID> ids(List<SalesCounterDirectory.Counter> counters) {
        return counters.stream().map(SalesCounterDirectory.Counter::id).toList();
    }

    /** Un turno sin puesto, abierto antes, vende desde el principal. */
    private Map<UUID, UUID> busy(UUID tenantId, UUID branchId, List<UUID> counters) {
        Map<UUID, UUID> busy = new HashMap<>();
        for (CashShift shift : shifts.listInCourse(tenantId, branchId)) {
            busy.put(shift.counterId() != null ? shift.counterId() : counters.getFirst(), shift.openedBy());
        }
        return busy;
    }

    private UUID lastOf(UUID tenantId, UUID branchId, UUID userId) {
        return shifts.lastCounterOf(tenantId, branchId, userId).orElse(null);
    }
}
