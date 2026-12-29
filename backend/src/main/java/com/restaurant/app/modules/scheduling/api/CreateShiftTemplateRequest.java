package com.restaurant.app.modules.scheduling.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record CreateShiftTemplateRequest(
    @NotNull(message = "La sucursal del turno es obligatoria.")
    UUID branchId,
    @NotNull(message = "La disciplina es obligatoria.")
    UUID disciplineId,
    UUID spaceId,
    UUID defaultStaffId,
    @Size(max = 140, message = "El título no puede superar los 140 caracteres.")
    String title,
    @Min(value = 1, message = "Selecciona al menos un día de la semana.")
    @Max(value = 127, message = "Máscara de días inválida.")
    int daysOfWeekMask,
    @NotNull(message = "La hora de inicio es obligatoria.")
    LocalTime startTime,
    @NotNull(message = "La hora de fin es obligatoria.")
    LocalTime endTime,
    @NotNull(message = "La fecha de inicio de vigencia es obligatoria.")
    LocalDate effectiveFrom,
    LocalDate effectiveUntil,
    String notes
) {
}
