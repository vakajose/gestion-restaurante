-- PB-100 / TASK-1077 (ADR-0044): Alineación cero-legacy de programas de Inventario.
-- Reemplaza INVENTORY_BATCH_HISTORY por INVENTORY_COUNTS (tab=counts) y actualiza etiquetas estándar.

INSERT INTO system_programs (
    code, parent_code, route_path, query_params_json,
    default_label, default_short_label, default_icon,
    test_id, exact_route, module, sort_order, is_active
) VALUES (
    'INVENTORY_COUNTS', 'INVENTORY_STOCK', '/inventory', '{"tab":"counts"}',
    'Conteo Físico', 'Conteo', 'clipboard-list',
    'nav-inventory-counts', FALSE, 'INVENTORY', 72, TRUE
)
ON CONFLICT (code) DO UPDATE SET
    parent_code = EXCLUDED.parent_code,
    route_path = EXCLUDED.route_path,
    query_params_json = EXCLUDED.query_params_json,
    default_label = EXCLUDED.default_label,
    default_short_label = EXCLUDED.default_short_label,
    default_icon = EXCLUDED.default_icon,
    test_id = EXCLUDED.test_id,
    exact_route = EXCLUDED.exact_route,
    module = EXCLUDED.module,
    sort_order = EXCLUDED.sort_order,
    is_active = EXCLUDED.is_active;

UPDATE system_programs
SET default_label = 'Stock y Artículos',
    default_short_label = 'Inventario',
    default_icon = 'box-minimalistic'
WHERE code = 'INVENTORY_STOCK';

UPDATE system_programs
SET default_label = 'Compras y Lotes',
    default_short_label = 'Compras',
    default_icon = 'receipt-list'
WHERE code = 'INVENTORY_BATCH_LOAD';

UPDATE system_programs
SET default_label = 'Kardex y Bajas',
    default_short_label = 'Kardex',
    default_icon = 'refresh',
    sort_order = 73
WHERE code = 'INVENTORY_KARDEX';

INSERT INTO program_permissions (program_code, permission_code, relation_type) VALUES
('INVENTORY_COUNTS', 'inventory:read', 'REQUIRED_ACCESS'),
('INVENTORY_COUNTS', 'inventory:adjust', 'OPTIONAL_ACTION')
ON CONFLICT (program_code, permission_code) DO UPDATE SET
    relation_type = EXCLUDED.relation_type;

INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled)
SELECT vertical_code, 'INVENTORY_COUNTS', is_default_enabled
FROM vertical_programs
WHERE program_code = 'INVENTORY_BATCH_HISTORY'
ON CONFLICT (vertical_code, program_code) DO NOTHING;

INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled) VALUES
('RESTAURANT', 'INVENTORY_COUNTS', TRUE),
('GYM', 'INVENTORY_COUNTS', TRUE),
('RETAIL', 'INVENTORY_COUNTS', TRUE)
ON CONFLICT (vertical_code, program_code) DO NOTHING;

INSERT INTO tenant_program_overrides (tenant_id, program_code, effect, reason, updated_by_admin_id, updated_at)
SELECT tenant_id, 'INVENTORY_COUNTS', effect, reason, updated_by_admin_id, updated_at
FROM tenant_program_overrides
WHERE program_code = 'INVENTORY_BATCH_HISTORY'
ON CONFLICT (tenant_id, program_code) DO NOTHING;

DELETE FROM tenant_program_overrides WHERE program_code = 'INVENTORY_BATCH_HISTORY';
DELETE FROM vertical_programs WHERE program_code = 'INVENTORY_BATCH_HISTORY';
DELETE FROM program_permissions WHERE program_code = 'INVENTORY_BATCH_HISTORY';
DELETE FROM system_programs WHERE code = 'INVENTORY_BATCH_HISTORY';
