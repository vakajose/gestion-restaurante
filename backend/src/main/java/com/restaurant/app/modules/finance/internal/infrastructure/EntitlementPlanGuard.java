package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.modules.finance.internal.application.PlanGuard;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
class EntitlementPlanGuard implements PlanGuard {

    private final TenantEntitlementService entitlements;

    EntitlementPlanGuard(TenantEntitlementService entitlements) {
        this.entitlements = entitlements;
    }

    @Override
    public void assertCashOperationsAllowed(UUID tenantId) {
        entitlements.assertPosAndShiftOperationsAllowed(tenantId);
    }
}
