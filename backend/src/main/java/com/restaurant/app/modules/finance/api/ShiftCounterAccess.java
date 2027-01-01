package com.restaurant.app.modules.finance.api;

import java.util.UUID;

/** Quién puede ver o contar el mostrador de un turno, según las reglas de Caja. */
public interface ShiftCounterAccess {

    /** Falla si el turno no existe o quien llama no puede verlo. */
    ShiftForCounterDto accessTo(UUID shiftId);
}
