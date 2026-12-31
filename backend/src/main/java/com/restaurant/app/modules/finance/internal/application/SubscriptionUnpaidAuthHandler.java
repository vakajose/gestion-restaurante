package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Habilita asignar una suscripción sin cobro; la ejecuta el módulo de suscripciones. */
@Component
class SubscriptionUnpaidAuthHandler implements AuthorizationActionHandler {

    @Override
    public String requestType() {
        return "SUBSCRIPTION_UNPAID";
    }

    @Override
    public String label() {
        return "Suscripción sin cobro";
    }

    @Override
    public BigDecimal resolveAmount(UUID tenantId, CreateShiftAuthorizationRequest request) {
        return request.amount() != null ? request.amount() : BigDecimal.ZERO;
    }
}
