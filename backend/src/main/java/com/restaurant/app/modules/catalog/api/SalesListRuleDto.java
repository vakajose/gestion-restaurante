package com.restaurant.app.modules.catalog.api;

/**
 * Regla declarativa por lote (Categoría o Tipado de vendible) en una Lista de Ventas (TASK-916).
 */
public record SalesListRuleDto(
    String ruleType,
    String targetValue
) {
}
