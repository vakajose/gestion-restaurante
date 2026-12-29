package com.restaurant.app.modules.company.api;

import java.time.Instant;
import java.util.List;

public record OnboardingGuideProgressDto(
    List<String> completedSteps,
    boolean dismissed,
    Instant updatedAt
) {
}
