-- ============================================================================
-- V55__staff_scheduling_and_compensation.sql
-- TASK-1056 (PB-109 / PB-110 / ADR-0041):
--   1. Directorio multi-vertical de Personal (staff_members), migración desde coaches
--   2. Horarios, Turnos, Disciplinas y Salones (disciplines, schedule_spaces,
--      shift_templates, shift_occurrences)
--   3. Políticas y Cortes de Compensación Operativa (staff_compensation_policies,
--      staff_settlement_batches, staff_settlement_items) + migración de comisiones
--   4. RBAC staff:*, scheduling:*, compensation:* y programas STAFF_MANAGEMENT /
--      SCHEDULING_CALENDAR (retirando COACHES_MANAGEMENT)
-- ============================================================================

CREATE TABLE IF NOT EXISTS staff_members (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    user_id UUID REFERENCES app_users(id) ON DELETE SET NULL,
    full_name VARCHAR(160) NOT NULL,
    document_number VARCHAR(50),
    phone VARCHAR(40),
    email VARCHAR(160),
    staff_category VARCHAR(30) NOT NULL DEFAULT 'COACH',
    engagement_type VARCHAR(30) NOT NULL DEFAULT 'INTERNAL',
    specialty_summary VARCHAR(160),
    require_attendance_override BOOLEAN,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    notes TEXT,
    deleted_at TIMESTAMPTZ,
    deleted_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO staff_members (
    id, tenant_id, branch_id, user_id, full_name, document_number, phone, email,
    staff_category, engagement_type, specialty_summary, require_attendance_override,
    status, notes, deleted_at, deleted_by, created_at, updated_at
)
SELECT
    c.id,
    c.tenant_id,
    c.branch_id,
    CASE
        WHEN c.user_id IS NULL THEN NULL
        WHEN ROW_NUMBER() OVER (PARTITION BY c.tenant_id, c.user_id ORDER BY c.deleted_at NULLS FIRST, c.created_at) = 1 THEN c.user_id
        ELSE NULL
    END,
    c.full_name,
    CASE
        WHEN c.document_number IS NULL OR TRIM(c.document_number) = '' THEN NULL
        WHEN ROW_NUMBER() OVER (PARTITION BY c.tenant_id, UPPER(TRIM(c.document_number)) ORDER BY c.deleted_at NULLS FIRST, c.created_at) = 1 THEN TRIM(c.document_number)
        ELSE NULL
    END,
    c.phone,
    c.email,
    'COACH',
    'INTERNAL',
    c.specialty,
    NULL,
    COALESCE(c.status, 'ACTIVE'),
    c.notes,
    c.deleted_at,
    c.deleted_by,
    c.created_at,
    c.updated_at
FROM coaches c
ON CONFLICT (id) DO NOTHING;

CREATE INDEX IF NOT EXISTS idx_staff_members_tenant_status
    ON staff_members (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_staff_members_tenant_document
    ON staff_members (tenant_id, UPPER(TRIM(document_number)))
    WHERE document_number IS NOT NULL AND TRIM(document_number) <> '' AND deleted_at IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_staff_members_tenant_user
    ON staff_members (tenant_id, user_id)
    WHERE user_id IS NOT NULL AND deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS disciplines (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    name VARCHAR(120) NOT NULL,
    code VARCHAR(40),
    color_hex VARCHAR(16) NOT NULL DEFAULT '#0EA5E9',
    icon VARCHAR(40) NOT NULL DEFAULT 'fitness',
    discipline_mode VARCHAR(30) NOT NULL DEFAULT 'DIRECTED_CLASS',
    is_default_open BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    notes TEXT,
    deleted_at TIMESTAMPTZ,
    deleted_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_disciplines_tenant_deleted
    ON disciplines (tenant_id)
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_disciplines_default_open
    ON disciplines (tenant_id, COALESCE(branch_id, '00000000-0000-0000-0000-000000000000'::uuid))
    WHERE is_default_open = TRUE AND deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS schedule_spaces (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    capacity INTEGER,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    notes TEXT,
    deleted_at TIMESTAMPTZ,
    deleted_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_schedule_spaces_tenant_branch
    ON schedule_spaces (tenant_id, branch_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS shift_templates (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    discipline_id UUID NOT NULL REFERENCES disciplines(id) ON DELETE RESTRICT,
    space_id UUID REFERENCES schedule_spaces(id) ON DELETE SET NULL,
    default_staff_id UUID REFERENCES staff_members(id) ON DELETE SET NULL,
    title VARCHAR(140),
    days_of_week_mask INTEGER NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    effective_from DATE NOT NULL,
    effective_until DATE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    notes TEXT,
    deleted_at TIMESTAMPTZ,
    deleted_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_shift_templates_tenant_branch
    ON shift_templates (tenant_id, branch_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS shift_occurrences (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    template_id UUID REFERENCES shift_templates(id) ON DELETE CASCADE,
    shift_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    discipline_id UUID NOT NULL REFERENCES disciplines(id) ON DELETE RESTRICT,
    space_id UUID REFERENCES schedule_spaces(id) ON DELETE SET NULL,
    assigned_staff_id UUID REFERENCES staff_members(id) ON DELETE SET NULL,
    original_staff_id UUID REFERENCES staff_members(id) ON DELETE SET NULL,
    coverage_status VARCHAR(20) NOT NULL DEFAULT 'COVERED',
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_shift_occurrences_template_date
    ON shift_occurrences (template_id, shift_date)
    WHERE template_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_shift_occurrences_tenant_branch_date
    ON shift_occurrences (tenant_id, branch_id, shift_date);

CREATE TABLE IF NOT EXISTS staff_compensation_policies (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    staff_member_id UUID NOT NULL REFERENCES staff_members(id) ON DELETE CASCADE,
    discipline_id UUID REFERENCES disciplines(id) ON DELETE CASCADE,
    compensation_mode VARCHAR(30) NOT NULL DEFAULT 'MANUAL_ONLY',
    period_unit VARCHAR(20),
    rate_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    effective_from DATE NOT NULL DEFAULT CURRENT_DATE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_staff_comp_policy_active
    ON staff_compensation_policies (
        tenant_id,
        staff_member_id,
        COALESCE(discipline_id, '00000000-0000-0000-0000-000000000000'::uuid)
    )
    WHERE is_active = TRUE;

INSERT INTO staff_compensation_policies (
    id, tenant_id, branch_id, staff_member_id, discipline_id,
    compensation_mode, period_unit, rate_amount, effective_from, is_active, notes, created_at, updated_at
)
SELECT
    md5(c.id::text || ':legacy-policy')::uuid,
    c.tenant_id,
    c.branch_id,
    c.id,
    NULL,
    CASE
        WHEN c.base_salary > 0 THEN 'FIXED_PERIOD'
        WHEN c.commission_type = 'FIXED_PER_SESSION' AND c.commission_value > 0 THEN 'FIXED_PER_SHIFT'
        ELSE 'MANUAL_ONLY'
    END,
    CASE
        WHEN c.base_salary > 0 THEN 'MONTHLY'
        ELSE NULL
    END,
    CASE
        WHEN c.base_salary > 0 THEN c.base_salary
        WHEN c.commission_type = 'FIXED_PER_SESSION' AND c.commission_value > 0 THEN c.commission_value
        ELSE 0.00
    END,
    CURRENT_DATE,
    TRUE,
    'Política inicial migrada desde módulo Coaches',
    c.created_at,
    c.updated_at
FROM coaches c
WHERE c.deleted_at IS NULL
ON CONFLICT DO NOTHING;

CREATE TABLE IF NOT EXISTS staff_settlement_batches (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    staff_member_id UUID NOT NULL REFERENCES staff_members(id) ON DELETE RESTRICT,
    period_from DATE NOT NULL,
    period_to DATE NOT NULL,
    shifts_covered_count INTEGER NOT NULL DEFAULT 0,
    hours_worked NUMERIC(8,2) NOT NULL DEFAULT 0.00,
    valid_attendances_count INTEGER NOT NULL DEFAULT 0,
    unique_customers_count INTEGER NOT NULL DEFAULT 0,
    had_overlaps BOOLEAN NOT NULL DEFAULT FALSE,
    dedup_window_minutes INTEGER NOT NULL DEFAULT 60,
    calculated_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    manual_adjustment NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    final_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    approved_at TIMESTAMPTZ,
    approved_by UUID,
    paid_at TIMESTAMPTZ,
    paid_by UUID,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_staff_settlements_tenant_staff_period
    ON staff_settlement_batches (tenant_id, staff_member_id, period_to DESC);

CREATE TABLE IF NOT EXISTS staff_settlement_items (
    id UUID PRIMARY KEY,
    settlement_batch_id UUID NOT NULL REFERENCES staff_settlement_batches(id) ON DELETE CASCADE,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    item_type VARCHAR(30) NOT NULL,
    shift_date DATE NOT NULL,
    discipline_name VARCHAR(140),
    time_range_label VARCHAR(40),
    hours_worked NUMERIC(8,2) NOT NULL DEFAULT 0.00,
    valid_attendances INTEGER NOT NULL DEFAULT 0,
    unique_customers INTEGER NOT NULL DEFAULT 0,
    overlap_warning BOOLEAN NOT NULL DEFAULT FALSE,
    suggested_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    final_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_staff_settlement_items_batch
    ON staff_settlement_items (settlement_batch_id);

-- Migración histórica no destructiva de comisiones legacy
INSERT INTO staff_settlement_batches (
    id, tenant_id, branch_id, staff_member_id, period_from, period_to,
    shifts_covered_count, hours_worked, valid_attendances_count, unique_customers_count,
    had_overlaps, dedup_window_minutes, calculated_amount, manual_adjustment, final_amount,
    status, approved_at, approved_by, paid_at, paid_by, notes, created_at, updated_at
)
SELECT
    md5(e.tenant_id::text || ':' || e.branch_id::text || ':' || e.coach_id::text || ':' || e.settlement_status)::uuid,
    e.tenant_id,
    e.branch_id,
    e.coach_id,
    MIN(e.entry_date),
    MAX(e.entry_date),
    COUNT(*)::INTEGER,
    0.00,
    0,
    0,
    FALSE,
    60,
    SUM(e.commission_amount),
    0.00,
    SUM(e.commission_amount),
    CASE
        WHEN e.settlement_status = 'PENDING' THEN 'DRAFT'
        WHEN e.settlement_status = 'PAID' THEN 'PAID'
        ELSE 'VOIDED'
    END,
    MAX(e.settled_at),
    (ARRAY_AGG(e.settled_by) FILTER (WHERE e.settled_by IS NOT NULL))[1],
    CASE WHEN e.settlement_status = 'PAID' THEN MAX(e.settled_at) ELSE NULL END,
    CASE WHEN e.settlement_status = 'PAID' THEN (ARRAY_AGG(e.settled_by) FILTER (WHERE e.settled_by IS NOT NULL))[1] ELSE NULL END,
    'Historial migrado desde comisiones de Coaches',
    MIN(e.created_at),
    COALESCE(MAX(e.settled_at), MAX(e.created_at))
FROM coach_commission_entries e
GROUP BY e.tenant_id, e.branch_id, e.coach_id, e.settlement_status
ON CONFLICT (id) DO NOTHING;

INSERT INTO staff_settlement_items (
    id, settlement_batch_id, tenant_id, item_type, shift_date, discipline_name,
    time_range_label, hours_worked, valid_attendances, unique_customers,
    overlap_warning, suggested_amount, final_amount, notes, created_at
)
SELECT
    e.id,
    md5(e.tenant_id::text || ':' || e.branch_id::text || ':' || e.coach_id::text || ':' || e.settlement_status)::uuid,
    e.tenant_id,
    'LEGACY_COMMISSION',
    e.entry_date,
    e.service_name,
    COALESCE(e.customer_name, 'Registro previo'),
    0.00,
    0,
    0,
    FALSE,
    e.commission_amount,
    e.commission_amount,
    e.notes,
    e.created_at
FROM coach_commission_entries e
ON CONFLICT (id) DO NOTHING;

-- RBAC: nuevos permisos granulares para Personal, Horarios y Compensación
INSERT INTO permissions (code, name, description, module) VALUES
('staff:read', 'Ver Personal y Colaboradores', 'Permite consultar el directorio de personal, categorías y coberturas', 'STAFF'),
('staff:write', 'Administrar Personal y Colaboradores', 'Permite registrar, editar y activar o inactivar colaboradores', 'STAFF'),
('staff:delete', 'Archivar Personal y Colaboradores', 'Permite enviar colaboradores sin bloqueos operativos a la Papelera', 'STAFF'),
('scheduling:read', 'Ver Horarios, Turnos y Disciplinas', 'Permite consultar el calendario semanal, cronológico, plantillas, disciplinas y salones', 'SCHEDULING'),
('scheduling:write', 'Administrar Horarios, Turnos y Suplencias', 'Permite configurar disciplinas, salones, plantillas y registrar suplencias o cancelaciones', 'SCHEDULING'),
('scheduling:delete', 'Archivar Turnos, Disciplinas y Salones', 'Permite enviar plantillas, disciplinas o salones sin dependencias a la Papelera', 'SCHEDULING'),
('compensation:read', 'Ver Evaluación de Turnos y Cortes de Pago', 'Permite consultar cruces Turnos × Asistencias, políticas y cortes operativos', 'COMPENSATION'),
('compensation:write', 'Gestionar Políticas y Borradores de Pago', 'Permite configurar políticas y generar o editar borradores de liquidación', 'COMPENSATION'),
('compensation:approve', 'Aprobar, Pagar o Anular Cortes de Pago', 'Autoriza aprobar, marcar como pagado o anular cortes de compensación de personal', 'COMPENSATION')
ON CONFLICT (code) DO NOTHING;

-- Asignar todos los nuevos permisos a ADMIN_TENANT y SUPERADMIN
INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, p.code
FROM roles r
CROSS JOIN permissions p
WHERE r.tenant_id IS NOT NULL
  AND r.code IN ('ADMIN_TENANT', 'SUPERADMIN')
  AND p.code IN (
      'staff:read', 'staff:write', 'staff:delete',
      'scheduling:read', 'scheduling:write', 'scheduling:delete',
      'compensation:read', 'compensation:write', 'compensation:approve'
  )
ON CONFLICT (role_id, permission) DO NOTHING;

-- Asignar operación base a BRANCH_MANAGER
INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, p.code
FROM roles r
CROSS JOIN permissions p
WHERE r.tenant_id IS NOT NULL
  AND r.code = 'BRANCH_MANAGER'
  AND p.code IN (
      'staff:read', 'staff:write',
      'scheduling:read', 'scheduling:write',
      'compensation:read', 'compensation:write'
  )
ON CONFLICT (role_id, permission) DO NOTHING;

-- Migrar permisos equivalentes en roles personalizados existentes que tenían coaches:*
INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), rp.tenant_id, rp.role_id, mapped.new_perm
FROM role_permissions rp
JOIN (
    VALUES
        ('coaches:read', 'staff:read'),
        ('coaches:read', 'compensation:read'),
        ('coaches:read', 'scheduling:read'),
        ('coaches:write', 'staff:write'),
        ('coaches:write', 'compensation:write'),
        ('coaches:write', 'scheduling:write'),
        ('coaches:delete', 'staff:delete')
) AS mapped(old_perm, new_perm) ON rp.permission = mapped.old_perm
ON CONFLICT (role_id, permission) DO NOTHING;

-- Programas del sistema y visibilidad multi-vertical
INSERT INTO system_programs (
    code, parent_code, route_path, query_params_json, default_label, default_short_label,
    default_icon, test_id, exact_route, module, sort_order, is_active
) VALUES
(
    'STAFF_MANAGEMENT', NULL, '/staff', '{}', 'Personal', 'Personal',
    'users-group', 'nav-staff', FALSE, 'STAFF', 52, TRUE
),
(
    'SCHEDULING_CALENDAR', NULL, '/scheduling', '{}', 'Horarios y Turnos', 'Horarios',
    'calendar', 'nav-scheduling', FALSE, 'SCHEDULING', 54, TRUE
)
ON CONFLICT (code) DO UPDATE SET
    route_path = EXCLUDED.route_path,
    default_label = EXCLUDED.default_label,
    default_short_label = EXCLUDED.default_short_label,
    default_icon = EXCLUDED.default_icon,
    test_id = EXCLUDED.test_id,
    module = EXCLUDED.module,
    sort_order = EXCLUDED.sort_order,
    is_active = TRUE;

UPDATE system_programs
SET is_active = FALSE
WHERE code = 'COACHES_MANAGEMENT';

UPDATE system_programs
SET default_label = 'Gestión de Usuarios',
    default_short_label = 'Usuarios'
WHERE code = 'USERS_MANAGEMENT';

INSERT INTO program_permissions (program_code, permission_code, relation_type) VALUES
('STAFF_MANAGEMENT', 'staff:read', 'REQUIRED_ACCESS'),
('STAFF_MANAGEMENT', 'staff:write', 'OPTIONAL_ACTION'),
('STAFF_MANAGEMENT', 'staff:delete', 'OPTIONAL_ACTION'),
('STAFF_MANAGEMENT', 'compensation:read', 'OPTIONAL_ACTION'),
('STAFF_MANAGEMENT', 'compensation:write', 'OPTIONAL_ACTION'),
('STAFF_MANAGEMENT', 'compensation:approve', 'OPTIONAL_ACTION'),
('SCHEDULING_CALENDAR', 'scheduling:read', 'REQUIRED_ACCESS'),
('SCHEDULING_CALENDAR', 'scheduling:write', 'OPTIONAL_ACTION'),
('SCHEDULING_CALENDAR', 'scheduling:delete', 'OPTIONAL_ACTION'),
('REPORTS_CENTER', 'compensation:read', 'OPTIONAL_ACTION')
ON CONFLICT (program_code, permission_code) DO NOTHING;

INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled) VALUES
('GYM', 'STAFF_MANAGEMENT', TRUE),
('GYM', 'SCHEDULING_CALENDAR', TRUE),
('RESTAURANT', 'STAFF_MANAGEMENT', FALSE),
('RESTAURANT', 'SCHEDULING_CALENDAR', FALSE),
('RETAIL', 'STAFF_MANAGEMENT', FALSE),
('RETAIL', 'SCHEDULING_CALENDAR', FALSE)
ON CONFLICT (vertical_code, program_code) DO UPDATE
SET is_default_enabled = EXCLUDED.is_default_enabled;

UPDATE vertical_programs
SET is_default_enabled = FALSE
WHERE program_code = 'COACHES_MANAGEMENT';

-- Actualizar perfiles persistidos si existen (renombrar pestaña Empresa->Usuarios y actualizar GYM desde coaches legacy)
UPDATE vertical_profiles
SET menu_sections_json = REPLACE(
        REPLACE(menu_sections_json, '"id":"users","label":"Personal"', '"id":"users","label":"Usuarios"'),
        '"shortLabel":"Personal"',
        '"shortLabel":"Usuarios"'
    ),
    updated_at = NOW()
WHERE menu_sections_json LIKE '%"id":"users","label":"Personal"%';
