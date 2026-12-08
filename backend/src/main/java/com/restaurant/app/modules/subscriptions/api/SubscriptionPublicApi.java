package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SubscriptionPublicApi {

    List<CustomerSubscriptionDto> listCustomerSubscriptions(UUID tenantId, UUID customerId);

    AccessAnalyticsSnapshotDto getAccessAnalytics(
        UUID tenantId,
        UUID branchId,
        Instant from,
        Instant to,
        String timezone
    );
}
