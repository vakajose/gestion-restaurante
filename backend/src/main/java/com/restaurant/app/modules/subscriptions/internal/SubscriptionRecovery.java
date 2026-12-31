package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.recovery.api.ProcessSubject;
import com.restaurant.app.core.recovery.api.RecoverableListener;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.customers.api.CustomerCreatedEvent;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.stream.Collectors;

/** Procesos de Membresías que se reintentan. Los identificadores se guardan con cada evento: no cambiarlos. */
@Configuration(proxyBeanMethods = false)
class SubscriptionRecovery {

    static final String SALE_ACTIVATION = "subscriptions.sale-activation";
    static final String SALE_CANCELLATION = "subscriptions.sale-cancellation";
    static final String CUSTOMER_ONBOARDING = "subscriptions.customer-onboarding";

    /** Guarda con el fallo desde cuándo empezará el plan: cambiar el parámetro después no lo afecta. */
    @Bean
    RecoverableListener<OrderPaidEvent> saleActivationRecovery(ConfigurationPublicApi configuration) {
        return new RecoverableListener<>(
            SALE_ACTIVATION,
            OrderPaidEvent.class,
            event -> new ProcessSubject(
                event.tenantId(), event.branchId(), event.orderId(), event.ticketNumber(),
                event.items().stream().map(item -> item.quantity() + " × " + item.dishName()).collect(Collectors.joining(", ")),
                event.paidAt()),
            event -> configuration.getString(
                SystemParameter.GYM_RECOVERED_SUBSCRIPTION_START, event.branchId(), event.tenantId())
        );
    }

    @Bean
    RecoverableListener<OrderCancelledEvent> membershipCancellationRecovery() {
        return new RecoverableListener<>(SALE_CANCELLATION, OrderCancelledEvent.class, event -> new ProcessSubject(
            event.tenantId(), event.branchId(), event.orderId(), event.ticketNumber(), null, event.cancelledAt()));
    }

    @Bean
    RecoverableListener<CustomerCreatedEvent> customerOnboardingRecovery() {
        return new RecoverableListener<>(CUSTOMER_ONBOARDING, CustomerCreatedEvent.class, event -> new ProcessSubject(
            event.tenantId(), event.branchId(), event.customerId(), event.fullName(), null, event.createdAt()));
    }
}
