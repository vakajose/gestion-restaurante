package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.subscriptions.api.ContractScheduleDto;
import com.restaurant.app.modules.subscriptions.api.PlanDisciplineDto;
import com.restaurant.app.modules.subscriptions.api.PlanDisciplineRequest;
import com.restaurant.app.modules.subscriptions.internal.disciplines.application.PlanDisciplineService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
class PlanDisciplineController {

    private final PlanDisciplineService service;

    PlanDisciplineController(PlanDisciplineService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/subscription-plans/{planId}/disciplines")
    @PreAuthorize("hasAnyAuthority('subscription_plans:read', 'subscriptions:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public List<PlanDisciplineDto> planDisciplines(@PathVariable UUID planId) {
        return service.getPlanDisciplines(TenantContextHolder.getRequiredTenantId(), planId);
    }

    @PutMapping("/api/v1/subscription-plans/{planId}/disciplines")
    @PreAuthorize("hasAuthority('subscription_plans:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public List<PlanDisciplineDto> replacePlanDisciplines(
        @PathVariable UUID planId,
        @RequestBody List<PlanDisciplineRequest> requests
    ) {
        return service.replacePlanDisciplines(TenantContextHolder.getRequiredTenantId(), planId, requests);
    }

    @GetMapping("/api/v1/subscriptions/{subscriptionId}/schedules")
    @PreAuthorize("hasAuthority('subscriptions:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public List<ContractScheduleDto> schedules(@PathVariable UUID subscriptionId) {
        return service.getContractSchedules(TenantContextHolder.getRequiredTenantId(), subscriptionId);
    }

    @PutMapping("/api/v1/subscriptions/{subscriptionId}/schedules")
    @PreAuthorize("hasAuthority('subscriptions:manage') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public List<ContractScheduleDto> replaceSchedules(
        @PathVariable UUID subscriptionId,
        @RequestBody List<ContractScheduleDto> requests
    ) {
        return service.replaceContractSchedules(
            TenantContextHolder.getRequiredTenantId(), subscriptionId, requests, TenantContextHolder.getUserId());
    }
}
