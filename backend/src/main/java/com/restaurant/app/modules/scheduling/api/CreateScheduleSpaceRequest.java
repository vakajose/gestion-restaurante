package com.restaurant.app.modules.scheduling.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateScheduleSpaceRequest(
    @NotNull(message = "La sucursal del salón es obligatoria.")
    UUID branchId,
    @NotBlank(message = "El nombre del salón es obligatorio.")
    @Size(max = 120, message = "El nombre del salón no puede superar los 120 caracteres.")
    String name,
    @Min(value = 1, message = "La capacidad mínima es 1.")
    Integer capacity,
    String notes
) {
}
