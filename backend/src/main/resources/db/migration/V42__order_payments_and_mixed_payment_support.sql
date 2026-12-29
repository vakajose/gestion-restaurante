-- V42: Soporte multi-pago / pago mixto en POS (order_payments) y backfill idempotente

CREATE TABLE IF NOT EXISTS order_payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    payment_method VARCHAR(20) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_order_payments_tenant_order
    ON order_payments (tenant_id, order_id);

CREATE INDEX IF NOT EXISTS idx_order_payments_tenant_method
    ON order_payments (tenant_id, payment_method);

INSERT INTO order_payments (tenant_id, order_id, payment_method, amount, created_at)
SELECT o.tenant_id,
       o.id,
       UPPER(TRIM(o.payment_method)),
       o.total_amount,
       COALESCE(o.closed_at, o.created_at, CURRENT_TIMESTAMP)
FROM orders o
WHERE o.payment_method IS NOT NULL
  AND TRIM(o.payment_method) <> ''
  AND UPPER(TRIM(o.payment_method)) <> 'MIXED'
  AND o.total_amount > 0
  AND NOT EXISTS (
      SELECT 1
      FROM order_payments op
      WHERE op.order_id = o.id
  );
