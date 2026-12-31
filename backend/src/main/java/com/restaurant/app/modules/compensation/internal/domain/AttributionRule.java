package com.restaurant.app.modules.compensation.internal.domain;

import com.restaurant.app.core.common.exception.ValidationException;

import java.util.List;

/**
 * Regla única de una sucursal para contar los ingresos.
 *
 * @param postMinutes minutos tras el inicio en que aún se entra a una clase; vacío = toda la clase
 */
public record AttributionRule(
    List<AttributionStep> chain,
    OrderingMode ordering,
    int preMinutes,
    Integer postMinutes,
    boolean allowCashier
) {
    public AttributionRule {
        chain = chain == null ? List.of() : List.copyOf(chain);
        if (chain.isEmpty() || chain.stream().distinct().count() != chain.size()) {
            throw new ValidationException("Activa al menos un paso de la regla, sin repetirlos.");
        }
        ordering = ordering == null ? OrderingMode.PLAN_PRIORITY_FIRST : ordering;
        if (preMinutes < 0 || preMinutes > 60 || (postMinutes != null && (postMinutes < 0 || postMinutes > 120))) {
            throw new ValidationException("La tolerancia admite de 0 a 60 minutos antes y de 0 a 120 después.");
        }
    }

    public static AttributionRule defaults() {
        return new AttributionRule(List.of(AttributionStep.values()), OrderingMode.PLAN_PRIORITY_FIRST, 15, 15, false);
    }
}
