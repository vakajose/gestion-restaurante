package com.restaurant.app.modules.finance.api;

import java.util.Map;
import java.util.UUID;

/**
 * Tipo de solicitud que aporta otro módulo. La decide quien supervisa turnos y su efecto se ejecuta al
 * escuchar {@link AuthorizationApprovedEvent}, dentro de la misma transacción.
 */
public interface ShiftRequestType {

    String requestType();

    /** Nombre en español para mensajes al usuario. */
    String label();

    /** Valida la solicitud y devuelve los datos que se guardan con ella. */
    Map<String, Object> prepare(UUID tenantId, CreateShiftAuthorizationRequest request);
}
