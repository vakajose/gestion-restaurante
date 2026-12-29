package com.restaurant.app.modules.subscriptions.api;

public record HourlyAccessPointDto(
    int hour,
    long count
) {
}
