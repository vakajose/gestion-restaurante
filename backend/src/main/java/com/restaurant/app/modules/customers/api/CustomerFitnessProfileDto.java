package com.restaurant.app.modules.customers.api;

import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;

public record CustomerFitnessProfileDto(
    @Size(max = 120) String emergencyContactName,
    @Size(max = 30) String emergencyContactPhone,
    @Size(max = 2000) String medicalNotes,
    LocalDate medicalClearanceUntil,
    Instant updatedAt
) {
}
