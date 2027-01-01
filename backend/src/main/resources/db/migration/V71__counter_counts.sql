-- TASK-1128 etapa 5: conteo del mostrador de cada turno (verificación al abrir y conteo ciego al cerrar).

CREATE TABLE IF NOT EXISTS counter_counts (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    warehouse_id UUID NOT NULL REFERENCES inventory_warehouses(id) ON DELETE CASCADE,
    shift_id UUID NOT NULL,
    status VARCHAR(15) NOT NULL CHECK (status IN ('OPEN', 'CONFIRMED', 'RETURNED', 'SETTLED')),
    opened_at TIMESTAMPTZ NOT NULL,
    verified_at TIMESTAMPTZ,
    verified_by UUID,
    confirmed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_counter_counts_shift UNIQUE (tenant_id, shift_id)
);

CREATE INDEX IF NOT EXISTS idx_counter_counts_warehouse
    ON counter_counts (tenant_id, warehouse_id, confirmed_at DESC);

CREATE TABLE IF NOT EXISTS counter_count_lines (
    count_id UUID NOT NULL REFERENCES counter_counts(id) ON DELETE CASCADE,
    inventory_item_id UUID NOT NULL REFERENCES inventory_items(id) ON DELETE CASCADE,
    system_at_open NUMERIC(14, 4) NOT NULL,
    pending_at_open NUMERIC(14, 4) NOT NULL,
    opening_counted NUMERIC(14, 4),
    closing_counted NUMERIC(14, 4),
    zero_reason VARCHAR(255),
    expected_quantity NUMERIC(14, 4),
    system_at_close NUMERIC(14, 4),
    adjusted_quantity NUMERIC(14, 4) NOT NULL DEFAULT 0,
    covered BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (count_id, inventory_item_id)
);

INSERT INTO permissions (code, name, description, module) VALUES
('inventory:counter_count', 'Contar el Mostrador', 'Permite ver, verificar y contar el mostrador del turno, sin costos', 'INVENTORY')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, 'inventory:counter_count'
FROM roles r
WHERE r.tenant_id IS NOT NULL
  AND r.code IN ('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER', 'CASHIER')
ON CONFLICT (role_id, permission) DO NOTHING;
