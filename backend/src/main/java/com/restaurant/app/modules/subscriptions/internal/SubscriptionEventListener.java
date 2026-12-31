package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.recovery.api.ProcessRecovery;
import com.restaurant.app.core.recovery.api.RecoverableListener;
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
    private final ProcessRecovery processRecovery;
    private final RecoverableListener<OrderPaidEvent> saleActivation;
    private final RecoverableListener<OrderCancelledEvent> saleCancellation;
    private final RecoverableListener<CustomerCreatedEvent> customerOnboarding;

    SubscriptionEventListener(
        CustomerSubscriptionServiceImpl subscriptionService,
        AccessControlServiceImpl accessControlService,
        SubscriptionPlanServiceImpl planService,
        ProcessRecovery processRecovery,
        RecoverableListener<OrderPaidEvent> saleActivationRecovery,
        RecoverableListener<OrderCancelledEvent> membershipCancellationRecovery,
        RecoverableListener<CustomerCreatedEvent> customerOnboardingRecovery
    ) {
        this.subscriptionService = subscriptionService;
        this.accessControlService = accessControlService;
        this.planService = planService;
        this.processRecovery = processRecovery;
        this.saleActivation = saleActivationRecovery;
        this.saleCancellation = membershipCancellationRecovery;
        this.customerOnboarding = customerOnboardingRecovery;
    }

    @ApplicationModuleListener
    void onTenantOnboarded(TenantOnboardedEvent event) {
        if (event != null && "GYM_STANDARD".equalsIgnoreCase(event.businessTemplate())) {
            planService.seedStarterPlansForGymOnboarding(event.tenantId(), event.branchId());
        }
    }

    @ApplicationModuleListener(id = SubscriptionRecovery.SALE_ACTIVATION)
    void onOrderPaid(OrderPaidEvent event) {
        processRecovery.run(saleActivation, event, () -> {
            subscriptionService.activateFromOrderPaid(event);
            if (event.customerId() != null) {
                accessControlService.ensureActiveQrForCustomer(event.tenantId(), event.customerId());
            }
        });
    }

    @ApplicationModuleListener(id = SubscriptionRecovery.SALE_CANCELLATION)
    void onOrderCancelled(OrderCancelledEvent event) {
        processRecovery.run(saleCancellation, event, () -> subscriptionService.cancelFromOrderCancelled(event));
    }

    @ApplicationModuleListener(id = SubscriptionRecovery.CUSTOMER_ONBOARDING)
    void onCustomerCreated(CustomerCreatedEvent event) {
        processRecovery.run(customerOnboarding, event, () -> {
            accessControlService.ensureActiveQrForCustomer(event.tenantId(), event.customerId());
            subscriptionService.activateOnboardingTriggers(event);
        });
    }
}
