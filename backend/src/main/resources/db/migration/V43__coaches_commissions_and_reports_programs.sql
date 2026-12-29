-- TASK-1007 / PB-104 & PB-103: Directorio de Coaches, Políticas/Liquidación de Comisiones
-- y registro idempotente de programas COACHES_MANAGEMENT (/coaches) y REPORTS_CENTER (/reports).

CREATE TABLE IF NOT EXISTS coaches (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    user_id UUID REFERENCES app_users(id) ON DELETE SET NULL,
    full_name VARCHAR(160) NOT NULL,
    document_number VARCHAR(50),
    phone VARCHAR(40),
    email VARCHAR(160),
    specialty VARCHAR(120),
    schedule_mode VARCHAR(30) NOT NULL DEFAULT 'PER_SESSION',
    commission_type VARCHAR(30) NOT NULL DEFAULT 'PERCENTAGE',
    commission_value NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    base_salary NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_coaches_tenant_status
    ON coaches (tenant_id, status);

CREATE TABLE IF NOT EXISTS coach_commission_entries (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    coach_id UUID NOT NULL REFERENCES coaches(id) ON DELETE CASCADE,
    entry_date DATE NOT NULL,
    source_type VARCHAR(30) NOT NULL DEFAULT 'SESSION',
    source_reference VARCHAR(120),
    customer_name VARCHAR(160),
    service_name VARCHAR(160) NOT NULL,
    gross_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    commission_rate_or_fixed NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    commission_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    settlement_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    settled_at TIMESTAMPTZ,
    settled_by UUID,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_coach_commissions_tenant_coach_date
    ON coach_commission_entries (tenant_id, coach_id, entry_date DESC);

CREATE INDEX IF NOT EXISTS idx_coach_commissions_tenant_status
    ON coach_commission_entries (tenant_id, settlement_status);

INSERT INTO system_programs (
    code, parent_code, route_path, query_params_json, default_label, default_short_label,
    default_icon, test_id, exact_route, module, sort_order, is_active
) VALUES
(
    'COACHES_MANAGEMENT', NULL, '/coaches', '{}', 'Coaches y Comisiones', 'Coaches',
    'users-group', 'nav-gym-coaches', FALSE, 'COACHES', 48, TRUE
),
(
    'REPORTS_CENTER', NULL, '/reports', '{}', 'Centro de Reportes', 'Reportes',
    'pie-chart', 'nav-reports', FALSE, 'REPORTS', 82, TRUE
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO program_permissions (program_code, permission_code, relation_type) VALUES
('COACHES_MANAGEMENT', 'coaches:read', 'REQUIRED_ACCESS'),
('COACHES_MANAGEMENT', 'coaches:write', 'OPTIONAL_ACTION'),
('REPORTS_CENTER', 'reports:view', 'REQUIRED_ACCESS')
ON CONFLICT (program_code, permission_code) DO NOTHING;

INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled) VALUES
('GYM', 'COACHES_MANAGEMENT', TRUE),
('RESTAURANT', 'REPORTS_CENTER', TRUE),
('GYM', 'REPORTS_CENTER', TRUE),
('RETAIL', 'REPORTS_CENTER', TRUE)
ON CONFLICT (vertical_code, program_code) DO NOTHING;
