package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SubscriptionPublicApi {

    List<CustomerSubscriptionDto> listCustomerSubscriptions(UUID tenantId, UUID customerId);

    default AccessAnalyticsSnapshotDto getAccessAnalytics(
        UUID tenantId,
        UUID branchId,
        Instant from,
        Instant to,
        String timezone
    ) {
        return getAccessAnalytics(tenantId, branchId, from, to, timezone, null, null, null, null);
    }

    AccessAnalyticsSnapshotDto getAccessAnalytics(
        UUID tenantId,
        UUID branchId,
        Instant from,
        Instant to,
        String timezone,
        UUID customerId,
        Integer fromHour,
        Integer toHour,
        AccessDecision decision
    );

    List<GrantedAttendanceRecordDto> listGrantedAttendances(
        UUID tenantId,
        UUID branchId,
        Instant fromUtc,
        Instant toExclusiveUtc
    );
}
