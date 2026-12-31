package com.restaurant.app.modules.compensation.internal.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Avisos al configurar el reparto de un plan; no impiden guardarlo. */
public final class DisciplineWarnings {

    private DisciplineWarnings() {
    }

    public static List<String> of(
        Map<UUID, BigDecimal> weights,
        Map<UUID, String> names,
        Map<UUID, Set<UUID>> coaches,
        Set<UUID> paidBySessionValue
    ) {
        List<String> warnings = new ArrayList<>();
        weights.forEach((disciplineId, weight) -> {
            String name = names.getOrDefault(disciplineId, "Disciplina");
            Set<UUID> own = coaches.getOrDefault(disciplineId, Set.of());
            if (weight.signum() > 0 && own.isEmpty()) {
                warnings.add(name + " tiene parte del reparto y ningún colaborador en sus turnos de los próximos 14 días. "
                    + "Confirma si ese porcentaje queda para el negocio o pásalo a 0 %.");
            } else if (weight.signum() == 0 && !Collections.disjoint(own, paidBySessionValue)) {
                warnings.add(name + " tiene colaboradores pagados por valor de sesión: con 0 % "
                    + "los ingresos de este plan les valdrán Bs. 0,00.");
            }
        });
        return warnings;
    }
}
