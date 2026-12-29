package com.restaurant.app.modules.scheduling.api;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record UpsertShiftOccurrenceRequest(
    UUID branchId,
    UUID templateId,
    @NotNull(message = "La fecha del turno es obligatoria.")
    LocalDate shiftDate,
    LocalTime startTime,
    LocalTime endTime,
    UUID disciplineId,
    UUID spaceId,
    UUID assignedStaffId,
    @NotNull(message = "El estado de cobertura es obligatorio.")
    ShiftCoverageStatus coverageStatus,
    String notes
) {
}
