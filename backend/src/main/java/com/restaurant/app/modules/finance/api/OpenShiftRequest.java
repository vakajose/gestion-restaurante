package com.restaurant.app.modules.finance.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public record OpenShiftRequest(
    @NotNull(message = "El branchId es obligatorio")
    UUID branchId,

    @NotNull(message = "El monto inicial de caja es obligatorio")
    @DecimalMin(value = "0.00", message = "El monto inicial no puede ser negativo")
    BigDecimal initialCash,

    UUID menuTemplateId,

    Map<UUID, Integer> customQuotas,

    /** Mostrador propio; vacío para que se asigne el último usado o el primero libre. */
    UUID counterId
) {
    public OpenShiftRequest(UUID branchId, BigDecimal initialCash) {
        this(branchId, initialCash, null, null, null);
    }

    public OpenShiftRequest(UUID branchId, BigDecimal initialCash, UUID menuTemplateId, Map<UUID, Integer> customQuotas) {
        this(branchId, initialCash, menuTemplateId, customQuotas, null);
    }
}
