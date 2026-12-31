-- TASK-1128: devoluciones (§3.3 de la especificación de turnos).

-- 1. Cada devolución queda en el turno abierto donde se registró
CREATE TABLE IF NOT EXISTS refund_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    order_id UUID NOT NULL,
    ticket_number VARCHAR(30) NOT NULL,
    shift_id UUID NOT NULL REFERENCES cash_shifts(id) ON DELETE CASCADE,
    sale_shift_id UUID,
    method VARCHAR(10) NOT NULL,
    source VARCHAR(20) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    reason VARCHAR(30),
    authorization_id UUID,
    requested_by UUID,
    authorized_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_refund_records_order UNIQUE (order_id),
    CONSTRAINT refund_records_source_check CHECK (
        (method = 'CASH' AND source = 'DRAWER')
        OR (method = 'DIGITAL' AND source IN ('BUSINESS_ACCOUNT', 'EXTERNAL', 'NOT_RECORDED'))
    )
);

CREATE INDEX IF NOT EXISTS idx_refund_records_shift ON refund_records (tenant_id, shift_id);

-- 2. Anulaciones anteriores: el efectivo salió de la caja de su turno; de las digitales no se guardó el origen
INSERT INTO refund_records (
    tenant_id, branch_id, order_id, ticket_number, shift_id, sale_shift_id, method, source, amount, reason,
    requested_by, authorized_by, created_at
)
SELECT o.tenant_id, o.branch_id, o.id, o.ticket_number, s.id, s.id,
       CASE WHEN UPPER(COALESCE(o.refund_method, 'CASH')) = 'CASH' THEN 'CASH' ELSE 'DIGITAL' END,
       CASE WHEN UPPER(COALESCE(o.refund_method, 'CASH')) = 'CASH' THEN 'DRAWER' ELSE 'NOT_RECORDED' END,
       o.total_amount, o.cancellation_reason, o.cancelled_by, o.cancellation_authorized_by,
       COALESCE(o.cancelled_at, o.created_at)
FROM orders o
JOIN cash_shifts s ON s.id = o.cash_shift_id
WHERE UPPER(o.order_status) = 'CANCELLED' AND o.total_amount > 0
ON CONFLICT DO NOTHING;

-- 3. En una devolución digital, quien autoriza elige de dónde sale el dinero
ALTER TABLE shift_authorizations ADD COLUMN IF NOT EXISTS refund_source VARCHAR(20);
