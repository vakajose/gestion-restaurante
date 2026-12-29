package com.restaurant.app.modules.staff.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UpdateStaffMemberRequest(
    UUID branchId,
    UUID userId,
    @NotBlank(message = "El nombre completo es obligatorio.")
    @Size(max = 160, message = "El nombre completo no puede superar los 160 caracteres.")
    String fullName,
    @Size(max = 50, message = "El número de documento no puede superar los 50 caracteres.")
    String documentNumber,
    @Size(max = 40, message = "El teléfono no puede superar los 40 caracteres.")
    String phone,
    @Email(message = "El correo electrónico no tiene un formato válido.")
    @Size(max = 160, message = "El correo no puede superar los 160 caracteres.")
    String email,
    @NotNull(message = "La categoría operativa es obligatoria.")
    StaffCategory staffCategory,
    @NotNull(message = "El tipo de vínculo es obligatorio.")
    EngagementType engagementType,
    @Size(max = 160, message = "La especialidad no puede superar los 160 caracteres.")
    String specialtySummary,
    Boolean requireAttendanceOverride,
    String notes
) {
}
