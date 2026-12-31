package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.internal.application.AuthorizationActionHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Habilita la anulación; la ejecuta POS al recibir la autorización aprobada. */
@Component
class OrderCancellationAuthHandler implements AuthorizationActionHandler {

    private final JdbcClient jdbcClient;

    OrderCancellationAuthHandler(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public String requestType() {
        return "ORDER_CANCELLATION";
    }

    @Override
    public String label() {
        return "Anulación de venta";
    }

    @Override
    public BigDecimal resolveAmount(UUID tenantId, CreateShiftAuthorizationRequest request) {
        if (request.amount() != null) {
            return request.amount();
        }
        if (request.referenceId() == null) {
            throw new ValidationException("El monto o la orden referenciada son obligatorios para cancelar una orden");
        }
        return jdbcClient.sql("""
                SELECT total_amount
                FROM orders
                WHERE tenant_id = :tenantId AND id = :orderId
            """)
            .param("tenantId", tenantId)
            .param("orderId", request.referenceId())
            .query(BigDecimal.class)
            .optional()
            .orElseThrow(() -> new EntityNotFoundException("Order", request.referenceId()));
    }
}
