package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.company.api.TenantOnboardedEvent;
import com.restaurant.app.modules.customers.api.CustomerCreatedEvent;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class SubscriptionEventListener {

    private final CustomerSubscriptionServiceImpl subscriptionService;
    private final AccessControlServiceImpl accessControlService;
    private final SubscriptionPlanServiceImpl planService;

    SubscriptionEventListener(
        CustomerSubscriptionServiceImpl subscriptionService,
        AccessControlServiceImpl accessControlService,
        SubscriptionPlanServiceImpl planService
    ) {
        this.subscriptionService = subscriptionService;
        this.accessControlService = accessControlService;
        this.planService = planService;
    }

    @ApplicationModuleListener
    void onTenantOnboarded(TenantOnboardedEvent event) {
        if (event != null && "GYM_STANDARD".equalsIgnoreCase(event.businessTemplate())) {
            planService.seedStarterPlansForGymOnboarding(event.tenantId(), event.branchId());
        }
    }

    @ApplicationModuleListener
    void onOrderPaid(OrderPaidEvent event) {
        subscriptionService.activateFromOrderPaid(event);
        if (event.customerId() != null) {
            accessControlService.ensureActiveQrForCustomer(event.tenantId(), event.customerId());
        }
    }

    @ApplicationModuleListener
    void onOrderCancelled(OrderCancelledEvent event) {
        subscriptionService.cancelFromOrderCancelled(event);
    }

    @ApplicationModuleListener
    void onCustomerCreated(CustomerCreatedEvent event) {
        accessControlService.ensureActiveQrForCustomer(event.tenantId(), event.customerId());
        subscriptionService.activateOnboardingTriggers(event);
    }
}
