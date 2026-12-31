package com.restaurant.app.modules.subscriptions.internal.disciplines.application;

import com.restaurant.app.modules.subscriptions.api.AttendanceMomentDto;

import java.util.Optional;
import java.util.UUID;

/** Planes, contratos e ingresos del resto del módulo. */
public interface ContractLookup {

    Optional<PlanScope> plan(UUID tenantId, UUID planId);

    Optional<UUID> planOfContract(UUID tenantId, UUID subscriptionId);

    Optional<AttendanceMomentDto> grantedAttendance(UUID tenantId, UUID attendanceId);
}
