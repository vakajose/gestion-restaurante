package com.restaurant.app.modules.subscriptions.api;

public record SubscriptionSummaryKpisDto(
    long activeCount,
    long scheduledCount,
    long frozenCount,
    long expiringSoonCount,
    long expiredCount
) {
}
