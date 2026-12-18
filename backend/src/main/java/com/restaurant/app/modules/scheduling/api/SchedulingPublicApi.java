package com.restaurant.app.modules.scheduling.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface SchedulingPublicApi {

    List<DisciplineDto> listDisciplines(UUID tenantId, UUID branchId, SchedulingStatus status);

    List<CalendarShiftDto> listEffectiveShifts(
        UUID tenantId,
        UUID branchId,
        LocalDate fromDate,
        LocalDate toDate,
        UUID staffMemberId,
        UUID disciplineId,
        UUID spaceId
    );
}
