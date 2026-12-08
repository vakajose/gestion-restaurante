package com.restaurant.app.modules.subscriptions.api;

import java.util.List;

public record AccessAnalyticsSnapshotDto(
    long totalCheckIns,
    long grantedCount,
    long graceCount,
    long deniedCount,
    long offlineCount,
    long uniqueMembers,
    List<DailyAccessPointDto> dailySeries,
    List<HourlyAccessPointDto> hourlyDistribution,
    List<AttendanceLogDto> recentLogs
) {
    public AccessAnalyticsSnapshotDto {
        dailySeries = dailySeries != null ? List.copyOf(dailySeries) : List.of();
        hourlyDistribution = hourlyDistribution != null ? List.copyOf(hourlyDistribution) : List.of();
        recentLogs = recentLogs != null ? List.copyOf(recentLogs) : List.of();
    }
}
