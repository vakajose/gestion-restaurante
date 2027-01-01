package com.restaurant.app.modules.finance.api;

/**
 * @param verified               el cajero verificó el mostrador al abrir
 * @param productsWithDifference cero mientras el conteo no se confirma
 */
public record CounterSummaryDto(boolean verified, int productsWithDifference) {}
