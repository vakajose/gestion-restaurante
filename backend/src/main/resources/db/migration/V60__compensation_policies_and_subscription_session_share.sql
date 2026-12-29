-- ============================================================================
-- V60: Políticas de Compensación Reutilizables (1:N), Historial de Asignaciones,
--      Estrategia SUBSCRIPTION_SESSION_SHARE y Precio Real en Suscripciones
-- Referencia: ADR-0041 §7, PB-109, TASK-1069 / TASK-1070
-- ============================================================================

-- 1. Persistir precio pagado y base de días en suscripciones de clientes
ALTER TABLE customer_subscriptions
    ADD COLUMN IF NOT EXISTS paid_amount NUMERIC(12,2) NULL;

ALTER TABLE customer_subscriptions
    ADD COLUMN IF NOT EXISTS billing_days_basis INTEGER NULL;

-- 2. Índice parcial de alto rendimiento para consultas de asistencias válidas por sucursal/rango
CREATE INDEX IF NOT EXISTS idx_attendance_logs_granted_branch_time
    ON attendance_logs (tenant_id, branch_id, checked_in_at)
    WHERE decision IN ('GRANTED', 'GRANTED_GRACE', 'OFFLINE_OPTIMISTIC');

-- 3. Catálogo reutilizable de Políticas de Compensación (1:N)
CREATE TABLE IF NOT EXISTS compensation_policies (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NULL REFERENCES branches(id) ON DELETE SET NULL,
    name VARCHAR(120) NOT NULL,
    compensation_mode VARCHAR(40) NOT NULL,
    period_unit VARCHAR(20) NULL,
    rate_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    config_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    notes VARCHAR(2000),
    deleted_at TIMESTAMPTZ NULL,
    deleted_by UUID NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_compensation_policies_tenant_active
    ON compensation_policies (tenant_id, is_active)
    WHERE deleted_at IS NULL;

-- 4. Asignaciones históricas por Colaborador y Disciplina (NULL = contrato general)
CREATE TABLE IF NOT EXISTS staff_policy_assignments (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NULL REFERENCES branches(id) ON DELETE SET NULL,
    staff_member_id UUID NOT NULL REFERENCES staff_members(id) ON DELETE CASCADE,
    discipline_id UUID NULL REFERENCES disciplines(id) ON DELETE SET NULL,
    policy_id UUID NOT NULL REFERENCES compensation_policies(id) ON DELETE RESTRICT,
    effective_from DATE NOT NULL,
    effective_until DATE NULL,
    notes VARCHAR(500),
    created_by UUID NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_staff_policy_assignments_lookup
    ON staff_policy_assignments (tenant_id, staff_member_id, effective_from DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_staff_policy_assignment_open
    ON staff_policy_assignments (
        tenant_id,
        staff_member_id,
        COALESCE(discipline_id, '00000000-0000-0000-0000-000000000000'::uuid)
    )
    WHERE effective_until IS NULL;

-- 5. Migración no destructiva desde staff_compensation_policies (V55)
INSERT INTO compensation_policies (
    id, tenant_id, branch_id, name, compensation_mode, period_unit,
    rate_amount, config_json, is_active, notes, created_at, updated_at
)
SELECT
    p.id,
    p.tenant_id,
    p.branch_id,
    LEFT(
        COALESCE(s.full_name, 'Colaborador') || ' — ' ||
        CASE p.compensation_mode
            WHEN 'FIXED_PERIOD' THEN 'Fijo por período'
            WHEN 'HOURLY' THEN 'Por hora trabajada'
            WHEN 'FIXED_PER_SHIFT' THEN 'Fijo por turno'
            WHEN 'PER_ATTENDEE' THEN 'Por asistente válido'
            WHEN 'SUBSCRIPTION_SESSION_SHARE' THEN 'Participación por sesión'
            ELSE 'Solo evidencia'
        END,
        120
    ),
    p.compensation_mode,
    p.period_unit,
    p.rate_amount,
    '{}'::jsonb,
    p.is_active,
    p.notes,
    p.created_at,
    p.updated_at
FROM staff_compensation_policies p
LEFT JOIN staff_members s ON s.id = p.staff_member_id
ON CONFLICT (id) DO NOTHING;

INSERT INTO staff_policy_assignments (
    id, tenant_id, branch_id, staff_member_id, discipline_id, policy_id,
    effective_from, effective_until, notes, created_at, updated_at
)
SELECT
    md5('assign:' || p.id::text)::uuid,
    p.tenant_id,
    p.branch_id,
    p.staff_member_id,
    p.discipline_id,
    p.id,
    p.effective_from,
    CASE WHEN p.is_active THEN NULL ELSE p.effective_from END,
    p.notes,
    p.created_at,
    p.updated_at
FROM staff_compensation_policies p
ON CONFLICT DO NOTHING;

-- 6. Snapshot inmutable de política y evidencia en cortes de liquidación
ALTER TABLE staff_settlement_batches
    ADD COLUMN IF NOT EXISTS policy_id UUID NULL REFERENCES compensation_policies(id) ON DELETE SET NULL;

ALTER TABLE staff_settlement_batches
    ADD COLUMN IF NOT EXISTS policy_name VARCHAR(120) NULL;

ALTER TABLE staff_settlement_batches
    ADD COLUMN IF NOT EXISTS applied_mode VARCHAR(40) NULL;

ALTER TABLE staff_settlement_batches
    ADD COLUMN IF NOT EXISTS applied_mode_label VARCHAR(120) NULL;

ALTER TABLE staff_settlement_batches
    ADD COLUMN IF NOT EXISTS policy_config_snapshot_json JSONB NULL;

ALTER TABLE staff_settlement_batches
    ADD COLUMN IF NOT EXISTS evidence_snapshot_json JSONB NULL;
