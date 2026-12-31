package com.restaurant.app.modules.subscriptions.internal.disciplines.application;

import java.util.UUID;

/** @param branchId sucursal única del plan; vacía si se usa en varias */
public record PlanScope(UUID planId, UUID branchId) {
}
