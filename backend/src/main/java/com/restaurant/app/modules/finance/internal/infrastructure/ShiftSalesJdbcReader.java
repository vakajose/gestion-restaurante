package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.application.ShiftSalesReader;
import com.restaurant.app.modules.finance.internal.domain.MethodAmount;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
class ShiftSalesJdbcReader implements ShiftSalesReader {

    private final JdbcClient jdbcClient;

    ShiftSalesJdbcReader(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public List<MethodAmount> paidByMethod(UUID tenantId, UUID shiftId) {
        return query("""
            SELECT UPPER(op.payment_method) AS method, COALESCE(SUM(op.amount), 0) AS amount
            FROM order_payments op
            INNER JOIN orders o ON o.id = op.order_id
            WHERE o.tenant_id = :tenantId
              AND o.cash_shift_id = :shiftId
              AND UPPER(o.order_status) IN ('PAID', 'CANCELLED')
            GROUP BY UPPER(op.payment_method)
            """, tenantId, shiftId, MethodAmount.class);
    }

    @Override
    public List<SoldOrder> orders(UUID tenantId, UUID shiftId) {
        return query("""
            SELECT id, ticket_number, created_at, customer_name, payment_method, total_amount, order_status, order_type, cancellation_reason, receipt_print_count, last_printed_at
            FROM orders
            WHERE tenant_id = :tenantId AND cash_shift_id = :shiftId
            ORDER BY created_at DESC
            """, tenantId, shiftId, SoldOrder.class);
    }

    @Override
    public List<OrderPayment> payments(UUID tenantId, UUID shiftId) {
        return query("""
            SELECT op.order_id, UPPER(op.payment_method) AS payment_method, op.amount
            FROM order_payments op
            INNER JOIN orders o ON o.id = op.order_id
            WHERE o.tenant_id = :tenantId AND o.cash_shift_id = :shiftId
            ORDER BY op.created_at ASC
            """, tenantId, shiftId, OrderPayment.class);
    }

    private <T> List<T> query(String sql, UUID tenantId, UUID shiftId, Class<T> rowType) {
        return jdbcClient.sql(sql).param("tenantId", tenantId).param("shiftId", shiftId).query(rowType).list();
    }
}
