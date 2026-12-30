package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.modules.subscriptions.api.CreateSubscriptionPlanRequest;
import com.restaurant.app.modules.subscriptions.api.ReplacePlanTriggersRequest;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPlanDto;
import com.restaurant.app.modules.subscriptions.api.UpdateSubscriptionPlanRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController("memberSubscriptionPlanController")
@RequestMapping("/api/v1/subscription-plans")
class SubscriptionPlanController {

    private final SubscriptionPlanServiceImpl planService;

    SubscriptionPlanController(SubscriptionPlanServiceImpl planService) {
        this.planService = planService;
    }

    record UpdatePlanStatusRequest(@NotNull Boolean isActive, LifecycleExecutionRequest execution) {
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('subscription_plans:read', 'subscriptions:read', 'customers:read', 'access:checkin', 'access:checkin_kiosk', 'pos:access') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<SubscriptionPlanDto>> listPlans(
        @RequestParam(required = false) Boolean activeOnly,
        Authentication authentication
    ) {
        boolean canManagePlans = hasFullPlanReadPrivilege(authentication);
        Boolean effectiveActiveOnly = canManagePlans ? activeOnly : Boolean.TRUE;
        return ResponseEntity.ok(planService.listPlans(effectiveActiveOnly));
    }

    private boolean hasFullPlanReadPrivilege(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
            .anyMatch(a -> {
                String auth = a.getAuthority();
                return "subscription_plans:read".equals(auth)
                    || "ROLE_ADMIN_TENANT".equals(auth)
                    || "ROLE_SUPERADMIN".equals(auth);
            });
    }

    @PostMapping
    @PreAuthorize("hasAuthority('subscription_plans:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<SubscriptionPlanDto> createPlan(@Valid @RequestBody CreateSubscriptionPlanRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(planService.createPlan(req));
    }

    @PutMapping("/{planId}")
    @PreAuthorize("hasAuthority('subscription_plans:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<SubscriptionPlanDto> updatePlan(
        @PathVariable UUID planId,
        @Valid @RequestBody UpdateSubscriptionPlanRequest req
    ) {
        return ResponseEntity.ok(planService.updatePlan(planId, req));
    }

    @GetMapping("/{planId}/lifecycle-impact")
    @PreAuthorize("hasAuthority('subscription_plans:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> getLifecycleImpact(
        @PathVariable UUID planId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(planService.evaluateImpact(planId, action));
    }

    @PatchMapping("/{planId}/status")
    @PreAuthorize("hasAuthority('subscription_plans:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<SubscriptionPlanDto> updateStatus(
        @PathVariable UUID planId,
        @Valid @RequestBody UpdatePlanStatusRequest req
    ) {
        return ResponseEntity.ok(planService.updateStatus(planId, Boolean.TRUE.equals(req.isActive()), req.execution()));
    }

    @DeleteMapping("/{planId}")
    @PreAuthorize("hasAuthority('subscriptions:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> deletePlan(
        @PathVariable UUID planId,
        @RequestBody(required = false) LifecycleExecutionRequest execution
    ) {
        planService.deletePlan(planId, execution);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{planId}/triggers")
    @PreAuthorize("hasAuthority('subscription_plans:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<SubscriptionPlanDto> replaceTriggers(
        @PathVariable UUID planId,
        @Valid @RequestBody ReplacePlanTriggersRequest req
    ) {
        return ResponseEntity.ok(planService.replaceTriggers(planId, req));
    }
}
