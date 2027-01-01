package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Lo que la jornada hizo con la reposición: cuánto se movió o que se continuó sin ella. */
public record ReplenishmentRun(
    UUID tenantId, UUID branchId, UUID serviceSessionId, Status status,
    UUID decidedBy, Instant decidedAt, int products, BigDecimal units
) {
    public enum Status { DONE, SKIPPED }

    public boolean isDone() {
        return status == Status.DONE;
    }
}
