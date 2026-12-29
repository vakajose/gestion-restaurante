package com.restaurant.app.modules.staff.api;

import java.time.Instant;
import java.util.UUID;

public record StaffMemberDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String branchName,
    UUID userId,
    String linkedUsername,
    String fullName,
    String documentNumber,
    String phone,
    String email,
    StaffCategory staffCategory,
    String staffCategoryLabel,
    EngagementType engagementType,
    String engagementTypeLabel,
    String specialtySummary,
    Boolean requireAttendanceOverride,
    StaffStatus status,
    String statusLabel,
    String notes,
    Instant createdAt,
    Instant updatedAt
) {
}
