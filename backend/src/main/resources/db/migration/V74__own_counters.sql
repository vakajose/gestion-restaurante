-- TASK-1128 etapa 5: mostrador propio de un turno.

ALTER TABLE cash_shifts ADD COLUMN IF NOT EXISTS counter_id UUID;

CREATE INDEX IF NOT EXISTS idx_cash_shifts_opener_counter
    ON cash_shifts (tenant_id, branch_id, opened_by, opened_at DESC) WHERE counter_id IS NOT NULL;
