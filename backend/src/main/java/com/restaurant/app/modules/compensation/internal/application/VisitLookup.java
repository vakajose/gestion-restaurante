package com.restaurant.app.modules.compensation.internal.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface VisitLookup {

    record Moment(UUID branchId, Instant checkedInAt) {
    }

    Optional<Moment> find(UUID tenantId, UUID attendanceId);
}
