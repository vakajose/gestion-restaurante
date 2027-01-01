-- TASK-1128 / ADR-0045 (etapa 4): mostradores y almacenes por sucursal.
-- Todo el stock, los lotes y el historial actuales pasan al mostrador para no interrumpir ventas.

CREATE TABLE inventory_warehouses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    warehouse_type VARCHAR(20) NOT NULL CHECK (warehouse_type IN ('COUNTER', 'STORAGE')),
    is_default_sales_point BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inventory_warehouse_name UNIQUE (tenant_id, branch_id, name),
    CONSTRAINT chk_inventory_warehouse_sales_point CHECK (
        NOT is_default_sales_point OR (warehouse_type = 'COUNTER' AND is_active)
    )
);

CREATE UNIQUE INDEX uq_inventory_warehouse_sales_point
    ON inventory_warehouses(tenant_id, branch_id)
    WHERE is_default_sales_point;

-- Las sucursales sin inventario reciben sus dos lugares la primera vez que los usan.
WITH stocked_branches AS (
    SELECT tenant_id, branch_id FROM branch_stock
    UNION
    SELECT tenant_id, branch_id FROM inventory_lots
    UNION
    SELECT tenant_id, branch_id FROM kardex_movements
    UNION
    SELECT tenant_id, branch_id FROM inventory_count_sessions
)
INSERT INTO inventory_warehouses (tenant_id, branch_id, name, warehouse_type, is_default_sales_point)
SELECT s.tenant_id, s.branch_id, place.name, place.warehouse_type, place.is_default
FROM stocked_branches s
CROSS JOIN (VALUES
    ('Mostrador', 'COUNTER', TRUE),
    ('Almacén', 'STORAGE', FALSE)
) AS place(name, warehouse_type, is_default)
WHERE EXISTS (SELECT 1 FROM branches b WHERE b.id = s.branch_id AND b.tenant_id = s.tenant_id);

ALTER TABLE branch_stock ADD COLUMN warehouse_id UUID REFERENCES inventory_warehouses(id);
ALTER TABLE inventory_lots ADD COLUMN warehouse_id UUID REFERENCES inventory_warehouses(id);
ALTER TABLE kardex_movements ADD COLUMN warehouse_id UUID REFERENCES inventory_warehouses(id);
ALTER TABLE inventory_count_sessions ADD COLUMN warehouse_id UUID REFERENCES inventory_warehouses(id);

UPDATE branch_stock t SET warehouse_id = w.id
FROM inventory_warehouses w
WHERE w.tenant_id = t.tenant_id AND w.branch_id = t.branch_id AND w.is_default_sales_point;

UPDATE inventory_lots t SET warehouse_id = w.id
FROM inventory_warehouses w
WHERE w.tenant_id = t.tenant_id AND w.branch_id = t.branch_id AND w.is_default_sales_point;

UPDATE kardex_movements t SET warehouse_id = w.id
FROM inventory_warehouses w
WHERE w.tenant_id = t.tenant_id AND w.branch_id = t.branch_id AND w.is_default_sales_point;

UPDATE inventory_count_sessions t SET warehouse_id = w.id
FROM inventory_warehouses w
WHERE w.tenant_id = t.tenant_id AND w.branch_id = t.branch_id AND w.is_default_sales_point;

ALTER TABLE branch_stock ALTER COLUMN warehouse_id SET NOT NULL;
ALTER TABLE inventory_lots ALTER COLUMN warehouse_id SET NOT NULL;
ALTER TABLE kardex_movements ALTER COLUMN warehouse_id SET NOT NULL;

-- El stock y los lotes son únicos por lugar; el total de la sucursal es la suma.
DROP INDEX IF EXISTS uq_branch_stock_tenant_branch_item;
ALTER TABLE branch_stock ADD CONSTRAINT uq_branch_stock_tenant_warehouse_item
    UNIQUE (tenant_id, branch_id, warehouse_id, inventory_item_id);

ALTER TABLE inventory_lots DROP CONSTRAINT uq_inventory_lot_branch_item_code;
ALTER TABLE inventory_lots ADD CONSTRAINT uq_inventory_lot_warehouse_item_code
    UNIQUE (tenant_id, branch_id, warehouse_id, inventory_item_id, lot_code);

CREATE INDEX idx_kardex_reference_type ON kardex_movements(tenant_id, reference_id, movement_type);

-- Permisos: el gerente y el administrador trasladan; solo el administrador administra los lugares.
INSERT INTO permissions (code, name, description, module) VALUES
('inventory:transfer', 'Trasladar Stock entre Almacenes', 'Permite mover productos entre almacenes y mostradores de una sucursal', 'INVENTORY'),
('inventory:warehouses_manage', 'Administrar Almacenes y Mostradores', 'Permite crear, renombrar y desactivar almacenes y mostradores', 'INVENTORY')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, p.code
FROM roles r
CROSS JOIN (VALUES ('inventory:transfer'), ('inventory:warehouses_manage')) AS p(code)
WHERE r.tenant_id IS NOT NULL
  AND (r.code IN ('ADMIN_TENANT', 'SUPERADMIN')
       OR (r.code = 'BRANCH_MANAGER' AND p.code = 'inventory:transfer'))
ON CONFLICT (role_id, permission) DO NOTHING;

INSERT INTO system_programs (
    code, parent_code, route_path, query_params_json,
    default_label, default_short_label, default_icon,
    test_id, exact_route, module, sort_order, is_active
) VALUES (
    'INVENTORY_WAREHOUSES', 'INVENTORY_STOCK', '/inventory', '{"tab":"warehouses"}',
    'Almacenes y Mostradores', 'Almacenes', 'box-minimalistic',
    'nav-inventory-warehouses', FALSE, 'INVENTORY', 74, TRUE
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO program_permissions (program_code, permission_code, relation_type) VALUES
('INVENTORY_WAREHOUSES', 'inventory:read', 'REQUIRED_ACCESS'),
('INVENTORY_WAREHOUSES', 'inventory:transfer', 'OPTIONAL_ACTION'),
('INVENTORY_WAREHOUSES', 'inventory:warehouses_manage', 'OPTIONAL_ACTION')
ON CONFLICT (program_code, permission_code) DO NOTHING;

INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled)
SELECT vertical_code, 'INVENTORY_WAREHOUSES', is_default_enabled
FROM vertical_programs
WHERE program_code = 'INVENTORY_COUNTS'
ON CONFLICT (vertical_code, program_code) DO NOTHING;
