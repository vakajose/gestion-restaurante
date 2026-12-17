package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record StaffSettlementBatchDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String branchName,
    UUID staffMemberId,
    String staffMemberName,
    LocalDate periodFrom,
    LocalDate periodTo,
    int shiftsCoveredCount,
    BigDecimal hoursWorked,
    int validAttendancesCount,
    int uniqueCustomersCount,
    boolean hadOverlaps,
    int dedupWindowMinutes,
    BigDecimal calculatedAmount,
    BigDecimal manualAdjustment,
    BigDecimal finalAmount,
    SettlementStatus status,
    String statusLabel,
    Instant approvedAt,
    UUID approvedBy,
    Instant paidAt,
    UUID paidBy,
    String notes,
    Instant createdAt,
    Instant updatedAt,
    List<StaffSettlementItemDto> items
) {
    public StaffSettlementBatchDto {
        items = items != null ? List.copyOf(items) : List.of();
    }
}
