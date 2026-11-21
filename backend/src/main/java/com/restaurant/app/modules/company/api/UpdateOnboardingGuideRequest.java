package com.restaurant.app.modules.company.api;

import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateOnboardingGuideRequest(
    @Size(max = 20, message = "La guía no puede registrar más de 20 hitos")
    List<String> completedSteps,
    Boolean dismissed
) {
}
