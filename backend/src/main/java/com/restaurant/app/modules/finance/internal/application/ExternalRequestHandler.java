package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.ShiftRequestType;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Adapta el tipo de otro módulo: no mueve dinero y siempre lo decide un supervisor de turnos. */
record ExternalRequestHandler(ShiftRequestType type) implements AuthorizationActionHandler {

    @Override
    public String requestType() {
        return type.requestType();
    }

    @Override
    public String label() {
        return type.label();
    }

    @Override
    public BigDecimal resolveAmount(UUID tenantId, CreateShiftAuthorizationRequest request) {
        return BigDecimal.ZERO;
    }

    @Override
    public boolean requiresShiftSupervisor() {
        return true;
    }

    @Override
    public Map<String, Object> payload(UUID tenantId, CreateShiftAuthorizationRequest request) {
        return type.prepare(tenantId, request);
    }
}
