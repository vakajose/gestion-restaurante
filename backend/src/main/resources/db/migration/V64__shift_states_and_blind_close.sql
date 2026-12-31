-- TASK-1137 / ADR-0045: estados del turno, modalidad, cuadres, participantes e historial.

-- 1. Modalidad fijada al abrir. Con cajas individuales, los turnos en curso pasan a ser propios
ALTER TABLE cash_shifts
    ADD COLUMN IF NOT EXISTS sharing_mode VARCHAR(15) NOT NULL DEFAULT 'SHARED'
        CONSTRAINT cash_shifts_sharing_mode_check CHECK (sharing_mode IN ('SHARED', 'INDIVIDUAL'));

UPDATE cash_shifts s
SET sharing_mode = 'INDIVIDUAL'
WHERE s.status = 'OPEN'
  AND 'INDIVIDUAL_PER_CASHIER' = (
      SELECT UPPER(p.parameter_value)
      FROM system_parameter_values p
      WHERE p.parameter_key = 'finance.shift_concurrency_mode'
        AND (p.branch_id = s.branch_id
             OR (p.scope = 'TENANT' AND p.tenant_id = s.tenant_id)
             OR p.scope = 'GLOBAL')
      ORDER BY CASE p.scope WHEN 'BRANCH' THEN 1 WHEN 'TENANT' THEN 2 ELSE 3 END
      LIMIT 1
  );

-- 2. Estados nuevos: los turnos cerrados sin consolidar pasan a revisión
ALTER TABLE cash_shifts DROP CONSTRAINT IF EXISTS cash_shifts_status_check;

UPDATE cash_shifts SET status = 'IN_REVIEW' WHERE status = 'CLOSED';

ALTER TABLE cash_shifts
    ADD CONSTRAINT cash_shifts_status_check
        CHECK (status IN ('OPEN', 'CLOSING', 'IN_REVIEW', 'RETURNED', 'CONSOLIDATED'));

-- 3. Cuadres de cada turno (caja hoy; mostrador con los almacenes)
CREATE TABLE IF NOT EXISTS shift_reconciliations (
    shift_id UUID NOT NULL REFERENCES cash_shifts(id) ON DELETE CASCADE,
    kind VARCHAR(15) NOT NULL CHECK (kind IN ('CASH', 'COUNTER')),
    status VARCHAR(15) NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'RETURNED')),
    cashier_notes TEXT,
    return_reason TEXT,
    PRIMARY KEY (shift_id, kind)
);

INSERT INTO shift_reconciliations (shift_id, kind, status)
SELECT id, 'CASH', CASE WHEN status = 'OPEN' THEN 'PENDING' ELSE 'CONFIRMED' END
FROM cash_shifts
ON CONFLICT DO NOTHING;

-- 4. Quiénes vendieron en el turno: todos lo ven al cerrarse
CREATE TABLE IF NOT EXISTS shift_participants (
    shift_id UUID NOT NULL REFERENCES cash_shifts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    PRIMARY KEY (shift_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_shift_participants_user ON shift_participants (user_id);

INSERT INTO shift_participants (shift_id, user_id)
SELECT DISTINCT o.cash_shift_id, o.created_by
FROM orders o
JOIN cash_shifts s ON s.id = o.cash_shift_id
JOIN app_users u ON u.id = o.created_by
ON CONFLICT DO NOTHING;

-- 5. Historial del turno
CREATE TABLE IF NOT EXISTS shift_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    shift_id UUID NOT NULL REFERENCES cash_shifts(id) ON DELETE CASCADE,
    event_type VARCHAR(30) NOT NULL,
    actor_id UUID REFERENCES app_users(id) ON DELETE SET NULL,
    reason TEXT,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_shift_events_shift ON shift_events (tenant_id, shift_id, occurred_at);
