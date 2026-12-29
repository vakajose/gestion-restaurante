package com.restaurant.app.modules.subscriptions.api;

import java.time.LocalDate;

public record DailyAccessPointDto(
    LocalDate date,
    long total,
    long granted,
    long grace,
    long denied
) {
}
