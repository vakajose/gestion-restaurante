package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.company.api.BranchPublicApi;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

final class BranchDateSupport {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/La_Paz");

    private BranchDateSupport() {
    }

    static ZoneId resolveZone(BranchPublicApi branchPublicApi, UUID branchId) {
        if (branchPublicApi == null || branchId == null) {
            return DEFAULT_ZONE;
        }
        try {
            String raw = branchPublicApi.getBranchTimezone(branchId);
            if (raw != null && !raw.isBlank()) {
                return ZoneId.of(raw.trim());
            }
        } catch (Exception ignored) {
            // Fallback a zona operativa por defecto
        }
        return DEFAULT_ZONE;
    }

    static ZonedDateTime nowInBranch(BranchPublicApi branchPublicApi, UUID branchId) {
        return ZonedDateTime.now(resolveZone(branchPublicApi, branchId));
    }

    static Instant startOfTodayUtc(BranchPublicApi branchPublicApi, UUID branchId) {
        ZoneId zone = resolveZone(branchPublicApi, branchId);
        LocalDate today = LocalDate.now(zone);
        return today.atStartOfDay(zone).toInstant();
    }
}
