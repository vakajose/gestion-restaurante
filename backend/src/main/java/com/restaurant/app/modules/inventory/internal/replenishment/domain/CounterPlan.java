package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.util.List;
import java.util.UUID;

public record CounterPlan(UUID counterId, List<PlanLine> lines) {}
