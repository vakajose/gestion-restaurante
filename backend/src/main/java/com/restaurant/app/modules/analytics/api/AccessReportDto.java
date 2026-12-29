package com.restaurant.app.modules.analytics.api;

import com.restaurant.app.modules.subscriptions.api.AttendanceLogDto;
import com.restaurant.app.modules.subscriptions.api.DailyAccessPointDto;
import com.restaurant.app.modules.subscriptions.api.HourlyAccessPointDto;

import java.time.LocalDate;
import java.util.List;

public record AccessReportDto(
    LocalDate fromDate,
    LocalDate toDate,
    String timezone,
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
    public AccessReportDto {
        dailySeries = dailySeries != null ? List.copyOf(dailySeries) : List.of();
        hourlyDistribution = hourlyDistribution != null ? List.copyOf(hourlyDistribution) : List.of();
        recentLogs = recentLogs != null ? List.copyOf(recentLogs) : List.of();
    }
}
