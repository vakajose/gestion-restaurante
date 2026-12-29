package com.restaurant.app.modules.customers.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record CreateCustomerRequest(
    UUID homeBranchId,

    CustomerDocumentType documentType,

    @Size(max = 40, message = "El número de documento no puede superar 40 caracteres")
    String documentNumber,

    @NotBlank(message = "El nombre completo del cliente es obligatorio")
    @Size(max = 150, message = "El nombre completo no puede superar 150 caracteres")
    String fullName,

    @Size(max = 30, message = "El teléfono no puede superar 30 caracteres")
    String phone,

    @Email(message = "El correo electrónico no tiene un formato válido")
    @Size(max = 150, message = "El correo electrónico no puede superar 150 caracteres")
    String email,

    @Size(max = 255, message = "La dirección no puede superar 255 caracteres")
    String address,

    LocalDate birthDate,

    @Size(max = 2000)
    String notes,

    @Valid
    CustomerFitnessProfileDto fitnessProfile
) {
}
