package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.PlanSessionBreakdownDto;
import com.restaurant.app.modules.compensation.api.ShiftPlanBreakdownDto;

import java.math.BigDecimal;
import java.util.List;

record SettlementEvidenceSnapshot(
    BigDecimal totalSessionValue,
    List<PlanSessionBreakdownDto> planBreakdown,
    List<ShiftPlanBreakdownDto> shiftPlanBreakdown
) {
    SettlementEvidenceSnapshot {
        totalSessionValue = totalSessionValue != null ? totalSessionValue : BigDecimal.ZERO;
        planBreakdown = planBreakdown != null ? List.copyOf(planBreakdown) : List.of();
        shiftPlanBreakdown = shiftPlanBreakdown != null ? List.copyOf(shiftPlanBreakdown) : List.of();
    }

    static SettlementEvidenceSnapshot empty() {
        return new SettlementEvidenceSnapshot(BigDecimal.ZERO, List.of(), List.of());
    }
}
