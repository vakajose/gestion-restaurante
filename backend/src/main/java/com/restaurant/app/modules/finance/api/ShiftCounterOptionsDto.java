package com.restaurant.app.modules.finance.api;

import java.util.List;
import java.util.UUID;

/**
 * Mostradores que se pueden elegir al abrir un turno.
 *
 * @param selectable  falso cuando no hay puesto que elegir
 * @param suggestedId el último usado por quien consulta, si está libre
 */
public record ShiftCounterOptionsDto(boolean selectable, UUID suggestedId, List<Option> counters) {

    /** @param busyBy nombre de quien lo tiene; nulo si está libre */
    public record Option(UUID id, String name, boolean busy, String busyBy) {}
}
