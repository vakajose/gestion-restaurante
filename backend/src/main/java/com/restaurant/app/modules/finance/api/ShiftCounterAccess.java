package com.restaurant.app.modules.finance.api;

import java.util.List;
import java.util.UUID;

/** Quién puede ver o contar el mostrador de un turno, según las reglas de Caja. */
public interface ShiftCounterAccess {

    /** Falla si el turno no existe o quien llama no puede verlo. */
    ShiftForCounterDto accessTo(UUID shiftId);

    /** Solicitudes de un tipo hechas en el turno, con su decisión. */
    List<ShiftAuthorizationDto> requestsOf(UUID shiftId, String requestType);
}
