package com.restaurant.app.modules.subscriptions.internal.disciplines.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Reglas de las disciplinas de un plan: sin repetir, con reparto que suma 100 % y disponibles donde se usa. */
public final class PlanDisciplines {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private PlanDisciplines() {
    }

    public static void requireValid(List<Allocation> allocations) {
        if (allocations.isEmpty()) {
            return;
        }
        if (allocations.stream().anyMatch(a -> a.disciplineId() == null)
            || allocations.stream().map(Allocation::disciplineId).distinct().count() != allocations.size()) {
            throw new ValidationException("Cada disciplina del plan se elige una sola vez.");
        }
        if (allocations.stream().anyMatch(a -> a.dailyLimit() != null && a.dailyLimit() < 1)) {
            throw new ValidationException("El cupo diario debe ser mayor a cero, o quedar vacío.");
        }
        if (allocations.stream().anyMatch(a -> a.weightPct() == null || a.weightPct().signum() < 0)) {
            throw new ValidationException("Cada disciplina necesita un porcentaje de reparto de 0 a 100.");
        }
        BigDecimal total = allocations.stream().map(Allocation::weightPct).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(HUNDRED) != 0) {
            throw new ValidationException("El reparto entre disciplinas debe sumar 100 %.");
        }
    }

    /**
     * Un plan de una sucursal admite las disciplinas de esa sucursal y las comunes; los demás, solo las comunes.
     *
     * @param planBranch      sucursal del plan; vacía si se usa en varias
     * @param disciplineBranches sucursal propia de cada disciplina elegida; las comunes no aportan ninguna
     */
    public static void requireAvailable(UUID planBranch, Collection<UUID> disciplineBranches) {
        if (disciplineBranches.stream().allMatch(branch -> branch == null || branch.equals(planBranch))) {
            return;
        }
        throw new BusinessRuleException(planBranch == null
            ? "Un plan de varias sucursales solo admite disciplinas comunes a todas."
            : "Hay disciplinas de otra sucursal en el plan.");
    }
}
