package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.internal.application.CoachPay;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Qué colaboradores cobran según el valor de las sesiones. */
@Component
class SessionValueCoaches implements CoachPay {

    private final StaffPolicyAssignmentRepository assignments;
    private final CompensationPolicyRepository policies;

    SessionValueCoaches(StaffPolicyAssignmentRepository assignments, CompensationPolicyRepository policies) {
        this.assignments = assignments;
        this.policies = policies;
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
