package com.restaurant.app.modules.finance.api;

/**
 * Cuadre de mostrador de un turno.
 *
 * @param status                 PENDING, CONFIRMED o RETURNED
 * @param verified               se verificó al abrir
 * @param productsWithDifference nulo mientras el conteo no se confirma
 */
public record CounterStateDto(
    String status,
    boolean verified,
    Integer productsWithDifference,
    String cashierNotes,
    String returnReason
) {}
