package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.internal.domain.ShiftAuthorization;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Reglas propias de un tipo de solicitud. Agregar un tipo es agregar un bean: el ciclo
 * PENDING → APPROVED / REJECTED y los canales (PIN o remoto) son comunes a todos.
 */
public interface AuthorizationActionHandler {

    String requestType();

    /** Nombre en español para mensajes al usuario. */
    String label();

    /** Valida la solicitud y resuelve su monto; el servicio ya descartó montos negativos. */
    BigDecimal resolveAmount(UUID tenantId, CreateShiftAuthorizationRequest request);

    /** Efecto dentro de la misma transacción de la decisión. */
    default void onDecided(ShiftAuthorization authorization) {}
}
