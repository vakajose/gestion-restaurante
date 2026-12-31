package com.restaurant.app.modules.subscriptions.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Lo que otros módulos necesitan para saber a qué disciplina cuenta un ingreso. */
public interface ContractDisciplinesApi {

    Map<UUID, List<PlanDisciplineDto>> planDisciplines(UUID tenantId, Collection<UUID> planIds);

    Map<UUID, List<ContractScheduleDto>> contractSchedules(UUID tenantId, Collection<UUID> subscriptionIds);

    /** Vacío si el ingreso no existe o no fue permitido. */
    Optional<AttendanceMomentDto> findGrantedAttendance(UUID tenantId, UUID attendanceId);
}
