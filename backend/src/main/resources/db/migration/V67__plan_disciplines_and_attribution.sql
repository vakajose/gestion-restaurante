-- TASK-1125: planes multidisciplina y a qué disciplina cuenta cada ingreso.

-- 1. Disciplinas que habilita cada plan, con su reparto
CREATE TABLE IF NOT EXISTS membership_plan_disciplines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    plan_id UUID NOT NULL REFERENCES membership_plans(id) ON DELETE CASCADE,
    discipline_id UUID NOT NULL,
    space_id UUID,
    schedule_enforcement_mode VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    daily_limit INTEGER CHECK (daily_limit > 0),
    attribution_priority INTEGER NOT NULL,
    revenue_weight_pct NUMERIC(5, 2) NOT NULL CHECK (revenue_weight_pct BETWEEN 0 AND 100),
    CONSTRAINT membership_plan_disciplines_mode_check CHECK (schedule_enforcement_mode IN ('OPEN', 'REFERENTIAL', 'STRICT'))
);
CREATE INDEX IF NOT EXISTS idx_membership_plan_disciplines_plan ON membership_plan_disciplines (tenant_id, plan_id);

-- 2. Horario habitual de cada contrato
CREATE TABLE IF NOT EXISTS customer_subscription_schedules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    subscription_id UUID NOT NULL REFERENCES customer_subscriptions(id) ON DELETE CASCADE,
    discipline_id UUID NOT NULL,
    shift_template_id UUID,
    preferred_start_time TIME,
    preferred_end_time TIME,
    days_of_week_mask INTEGER NOT NULL DEFAULT 0,
    space_id UUID,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by UUID
);
CREATE INDEX IF NOT EXISTS idx_subscription_schedules_contract ON customer_subscription_schedules (tenant_id, subscription_id);

-- 3. Ajustes del operador sobre un ingreso; la bitácora de puerta no se toca
CREATE TABLE IF NOT EXISTS attendance_discipline_attributions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    attendance_log_id UUID NOT NULL REFERENCES attendance_logs(id) ON DELETE CASCADE,
    discipline_id UUID NOT NULL,
    attributed_by UUID,
    attributed_at TIMESTAMPTZ NOT NULL,
    notes VARCHAR(255),
    CONSTRAINT uq_attendance_discipline UNIQUE (attendance_log_id, discipline_id)
);
CREATE INDEX IF NOT EXISTS idx_attendance_attributions_log ON attendance_discipline_attributions (tenant_id, attendance_log_id);

-- 4. Regla única por sucursal: cómo se cuentan los ingresos
CREATE TABLE IF NOT EXISTS compensation_attribution_rules (
    branch_id UUID PRIMARY KEY REFERENCES branches(id) ON DELETE CASCADE,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    chain VARCHAR(100) NOT NULL,
    ordering_mode VARCHAR(30) NOT NULL,
    pre_minutes INTEGER NOT NULL,
    post_minutes INTEGER,
    allow_cashier BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by UUID
);

-- 5. Permiso para ajustar la disciplina de un ingreso
INSERT INTO permissions (code, name, description, module) VALUES
('compensation:override_attendance', 'Ajustar Disciplina de un Ingreso', 'Permite corregir a qué disciplina cuenta el ingreso de un socio', 'COMPENSATION')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, 'compensation:override_attendance'
FROM roles r
WHERE r.tenant_id IS NOT NULL
  AND r.code IN ('ADMIN_TENANT', 'SUPERADMIN')
ON CONFLICT (role_id, permission) DO NOTHING;

INSERT INTO program_permissions (program_code, permission_code, relation_type) VALUES
('STAFF_MANAGEMENT', 'compensation:override_attendance', 'OPTIONAL_ACTION')
ON CONFLICT (program_code, permission_code) DO NOTHING;
