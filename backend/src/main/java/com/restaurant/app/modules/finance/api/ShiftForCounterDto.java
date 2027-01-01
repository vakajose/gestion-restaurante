package com.restaurant.app.modules.finance.api;

import java.util.UUID;

/**
 * @param status        estado del turno
 * @param counterStatus estado de su cuadre de mostrador; nulo si no cuadra mostrador
 * @param mayOperate    quien llama puede verificar y contar
 */
public record ShiftForCounterDto(
    UUID shiftId,
    UUID branchId,
    String status,
    String counterStatus,
    boolean mayOperate,
    UUID counterId
) {}
