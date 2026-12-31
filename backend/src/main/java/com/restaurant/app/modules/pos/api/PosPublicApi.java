package com.restaurant.app.modules.pos.api;

import java.time.Instant;
import java.util.UUID;

public interface PosPublicApi {

    OrderDto placeOrder(CreateOrderRequest request);

    /**
     * Anula una orden pagada registrando motivos, canal de reembolso, política de merma y autorización (ADR-0019 / PB-031).
     */
    OrderDto cancelOrder(UUID tenantId, UUID orderId, CancelOrderRequest request, UUID currentUserId);

    /** Verdadero si la venta existe y está anulada. */
    boolean isOrderCancelled(UUID tenantId, UUID orderId);

    /**
     * Retorna el resumen de ventas agregadas (efectivo, tarjeta, otros métodos) para un turno de caja.
     */
    ShiftSalesSummaryDto getShiftSalesSummary(UUID tenantId, UUID cashShiftId);

    /**
     * Cuenta órdenes no anuladas dentro de una ventana temporal UTC [startInclusive, endExclusive).
     */
    long countActiveOrdersInRange(UUID tenantId, Instant startInclusive, Instant endExclusive);
}
