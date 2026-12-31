package com.restaurant.app.modules.compensation.internal.application;

import com.restaurant.app.modules.compensation.internal.domain.ClassShift;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lo que pasó y lo que hay programado en una sucursal. */
public interface BranchActivity {

    ZoneId zone(UUID branchId);

    int dedupMinutes(UUID tenantId, UUID branchId);

    /** Ingresos permitidos entre dos fechas de la sucursal, ambas incluidas. */
    List<Visit> visits(UUID tenantId, UUID branchId, LocalDate from, LocalDate to);

    /** Turnos que cuentan como trabajados. */
    List<ClassShift> workedShifts(UUID tenantId, UUID branchId, LocalDate from, LocalDate to);

    /** Colaboradores con turnos programados, por disciplina. */
    Map<UUID, Set<UUID>> coachesByDiscipline(UUID tenantId, UUID branchId, LocalDate from, LocalDate to);

    Map<UUID, String> disciplineNames(UUID tenantId);
}
