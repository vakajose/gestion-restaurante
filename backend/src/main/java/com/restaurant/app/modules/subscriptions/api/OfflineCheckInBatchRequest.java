package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OfflineCheckInBatchRequest(
    @NotNull List<@Valid OfflineCheckInItem> events
) {
    public OfflineCheckInBatchRequest {
        events = events != null ? List.copyOf(events) : List.of();
    }

    public record OfflineCheckInItem(
        @NotNull UUID clientEventId,
        UUID branchId,
        UUID customerId,
        CheckInCredentialType credentialType,
        String credentialValue,
        Instant checkedInAt
    ) {
    }
}
