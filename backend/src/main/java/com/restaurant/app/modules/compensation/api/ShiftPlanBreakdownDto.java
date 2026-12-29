package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ShiftPlanBreakdownDto(
    String shiftKey,
    LocalDate shiftDate,
    String timeRangeLabel,
    UUID disciplineId,
    String disciplineName,
    String policyName,
    CompensationMode appliedMode,
    String appliedModeLabel,
    int validAttendances,
    int uniqueCustomers,
    BigDecimal totalSessionValue,
    BigDecimal calculatedCompensation,
    boolean overlapWarning,
    List<PlanSessionBreakdownDto> byPlan
) {
    public ShiftPlanBreakdownDto {
        byPlan = byPlan != null ? List.copyOf(byPlan) : List.of();
    }
}
