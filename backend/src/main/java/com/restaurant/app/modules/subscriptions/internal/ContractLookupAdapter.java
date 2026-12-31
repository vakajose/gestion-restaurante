package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.AttendanceMomentDto;
import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.internal.disciplines.application.ContractLookup;
import com.restaurant.app.modules.subscriptions.internal.disciplines.application.PlanScope;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/** Da al flujo de disciplinas los planes, contratos e ingresos del módulo. */
@Component
class ContractLookupAdapter implements ContractLookup {

    private final SubscriptionPlanRepository planRepository;
    private final CustomerSubscriptionRepository subscriptionRepository;
    private final AttendanceLogRepository attendanceRepository;

    ContractLookupAdapter(
        SubscriptionPlanRepository planRepository,
        CustomerSubscriptionRepository subscriptionRepository,
        AttendanceLogRepository attendanceRepository
    ) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.attendanceRepository = attendanceRepository;
    }

    /** La sucursal única del plan, o vacía si se usa en varias o no tiene una fija. */
    static UUID onlyBranch(BranchScope scope, UUID defaultBranchId) {
        return scope == BranchScope.SINGLE_BRANCH ? defaultBranchId : null;
    }

    @Override
    public Optional<PlanScope> plan(UUID tenantId, UUID planId) {
        return planRepository.findByIdAndTenantIdAndDeletedAtIsNull(planId, tenantId)
            .map(plan -> new PlanScope(plan.getId(), onlyBranch(plan.getBranchScope(), plan.getDefaultBranchId())));
    }

    @Override
    public Optional<UUID> planOfContract(UUID tenantId, UUID subscriptionId) {
        return subscriptionRepository.findByIdAndTenantId(subscriptionId, tenantId).map(CustomerSubscription::getPlanId);
    }

    @Override
    public Optional<AttendanceMomentDto> grantedAttendance(UUID tenantId, UUID attendanceId) {
        return attendanceRepository.findById(attendanceId)
            .filter(log -> tenantId.equals(log.getTenantId()) && log.getDecision() == AccessDecision.GRANTED)
            .map(log -> new AttendanceMomentDto(attendanceId, log.getBranchId(), log.getCheckedInAt()));
    }
}
