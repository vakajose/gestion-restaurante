package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Un turno propio por mostrador (ADR-0045 §4.6). */
public final class OwnCounters {

    private OwnCounters() {}

    /** Con un solo mostrador no hay puesto que elegir: los turnos propios lo comparten. */
    public static boolean selectable(SharingMode mode, int counters) {
        return mode == SharingMode.INDIVIDUAL && counters > 1;
    }

    /** El último usado, si sigue libre; si no, el primero libre. */
    public static Optional<UUID> suggest(List<UUID> counters, Set<UUID> busy, UUID lastUsed) {
        if (lastUsed != null && counters.contains(lastUsed) && !busy.contains(lastUsed)) {
            return Optional.of(lastUsed);
        }
        return counters.stream().filter(counter -> !busy.contains(counter)).findFirst();
    }

    public static UUID choose(List<UUID> counters, Set<UUID> busy, UUID requested, UUID lastUsed) {
        if (requested == null) {
            return suggest(counters, busy, lastUsed)
                .orElseThrow(() -> new ResourceConflictException("No hay mostradores libres"));
        }
        if (!counters.contains(requested)) {
            throw new ValidationException("Elige un mostrador activo de esta sucursal");
        }
        if (busy.contains(requested)) {
            throw new ResourceConflictException("Ese mostrador ya tiene un turno abierto");
        }
        return requested;
    }
}
