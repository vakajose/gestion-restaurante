package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.UUID;

public record AttendanceMomentDto(UUID attendanceId, UUID branchId, Instant checkedInAt) {
}
