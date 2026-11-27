package com.restaurant.app.modules.subscriptions.api;

import java.util.List;

public record OfflineCheckInSyncResultDto(
    int totalReceived,
    int totalProcessed,
    List<CheckInResultDto> syncedResults
) {
    public OfflineCheckInSyncResultDto {
        syncedResults = syncedResults != null ? List.copyOf(syncedResults) : List.of();
    }
}
