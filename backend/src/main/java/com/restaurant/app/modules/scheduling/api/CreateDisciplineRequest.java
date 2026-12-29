package com.restaurant.app.modules.scheduling.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateDisciplineRequest(
    UUID branchId,
    @NotBlank(message = "El nombre de la disciplina es obligatorio.")
    @Size(max = 120, message = "El nombre de la disciplina no puede superar los 120 caracteres.")
    String name,
    @Size(max = 40, message = "El código no puede superar los 40 caracteres.")
    String code,
    @Size(max = 16, message = "El color no puede superar los 16 caracteres.")
    String colorHex,
    @Size(max = 40, message = "El icono no puede superar los 40 caracteres.")
    String icon,
    @NotNull(message = "La modalidad de la disciplina es obligatoria.")
    DisciplineMode disciplineMode,
    boolean isDefaultOpen,
    String notes
) {
}
