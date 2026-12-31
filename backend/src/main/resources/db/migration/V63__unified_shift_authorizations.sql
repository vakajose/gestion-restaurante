-- BUG-1104 / TASK-1128: cola única de autorizaciones de turno.

-- 1. Payload tipado por tipo de solicitud y nuevo tipo para la extracción de almacén a mostrador
ALTER TABLE shift_authorizations
    ADD COLUMN IF NOT EXISTS payload_json JSONB NULL;

ALTER TABLE shift_authorizations
    DROP CONSTRAINT IF EXISTS shift_authorizations_request_type_check;

ALTER TABLE shift_authorizations
    ADD CONSTRAINT shift_authorizations_request_type_check
        CHECK (request_type IN ('EXPENSE', 'ORDER_CANCELLATION', 'SUBSCRIPTION_UNPAID', 'WAREHOUSE_EXTRACTION'));

CREATE INDEX IF NOT EXISTS idx_shift_authorizations_shift_status
    ON shift_authorizations (tenant_id, cash_shift_id, status);

-- 2. Los gastos que ya esperaban aprobación entran a la cola (idempotente)
INSERT INTO shift_authorizations (
    tenant_id, branch_id, cash_shift_id, request_type, reference_id,
    requested_by, amount, status, justification, created_at
)
SELECT e.tenant_id, e.branch_id, e.cash_shift_id, 'EXPENSE', e.id,
       e.created_by, e.amount, 'PENDING', e.description, e.created_at
FROM expenses e
WHERE e.approval_status = 'PENDING_APPROVAL'
  AND NOT EXISTS (
      SELECT 1
      FROM shift_authorizations a
      WHERE a.tenant_id = e.tenant_id
        AND a.request_type = 'EXPENSE'
        AND a.reference_id = e.id
        AND a.status = 'PENDING'
  );
