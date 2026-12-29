package com.restaurant.app.modules.customers.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CustomerDto(
    UUID id,
    UUID tenantId,
    UUID homeBranchId,
    CustomerDocumentType documentType,
    String documentNumber,
    String fullName,
    String phone,
    String email,
    String address,
    LocalDate birthDate,
    String photoUrl,
    String notes,
    CustomerStatus status,
    CustomerFitnessProfileDto fitnessProfile,
    Instant createdAt,
    Instant updatedAt
) {
}
