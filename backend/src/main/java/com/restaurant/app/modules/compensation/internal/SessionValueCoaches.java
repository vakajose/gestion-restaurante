package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.SettlementStatus;
import com.restaurant.app.modules.compensation.internal.application.CoachPay;
import com.restaurant.app.modules.compensation.internal.domain.PaidPeriods;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Cómo y hasta cuándo se le pagó a cada colaborador. */
@Component
class SessionValueCoaches implements CoachPay {

    private final StaffPolicyAssignmentRepository assignments;
    private final CompensationPolicyRepository policies;
    private final StaffSettlementBatchRepository settlements;

    SessionValueCoaches(
        StaffPolicyAssignmentRepository assignments,
        CompensationPolicyRepository policies,
        StaffSettlementBatchRepository settlements
    ) {
        this.assignments = assignments;
        this.policies = policies;
        this.settlements = settlements;
    }

    @Override
    public PaidPeriods paidPeriods(UUID tenantId, UUID branchId, LocalDate from, LocalDate to) {
        return new PaidPeriods(settlements.searchBatches(tenantId, branchId, null, SettlementStatus.PAID, from, to).stream()
            .map(batch -> new PaidPeriods.Period(batch.getStaffMemberId(), batch.getPeriodFrom(), batch.getPeriodTo()))
            .toList());
    }

    @Override
    public Set<UUID> paidBySessionValue(UUID tenantId, Collection<UUID> staffIds) {
        return staffIds.stream()
            .filter(staffId -> assignments.findAssignments(tenantId, staffId, false).stream()
                .anyMatch(assignment -> policies.findById(assignment.getPolicyId())
                    .map(policy -> policy.getCompensationMode() == CompensationMode.SUBSCRIPTION_SESSION_SHARE)
                    .orElse(false)))
            .collect(Collectors.toSet());
    }
}
