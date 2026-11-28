-- TASK-914 + BUG-902: Catálogo Maestro de Programas, Recursos, Overrides por Tenant (GRANT/REVOKE + JSONB Copy-on-Write)
-- y unicidad estricta de Carta Completa por sucursal/empresa.

-- 1. BUG-902: Desactivar duplicados históricos de Carta Completa dejando vigente la más antigua
UPDATE daily_menus dm
SET is_active = FALSE
WHERE dm.is_full_catalog = TRUE
  AND dm.is_active = TRUE
  AND EXISTS (
      SELECT 1
      FROM daily_menus older
      WHERE older.tenant_id = dm.tenant_id
        AND older.is_full_catalog = TRUE
        AND older.is_active = TRUE
        AND (
            (older.branch_id IS NULL AND dm.branch_id IS NULL)
            OR older.branch_id = dm.branch_id
        )
        AND (older.created_at < dm.created_at OR (older.created_at = dm.created_at AND older.id < dm.id))
  );

CREATE UNIQUE INDEX IF NOT EXISTS uq_daily_menus_full_catalog_branch
    ON daily_menus (tenant_id, branch_id)
    WHERE is_full_catalog = TRUE AND is_active = TRUE AND branch_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_daily_menus_full_catalog_tenant
    ON daily_menus (tenant_id)
    WHERE is_full_catalog = TRUE AND is_active = TRUE AND branch_id IS NULL;

-- 2. TASK-914: Catálogo Maestro de Programas (Rutas/Subrutas reales del sistema)
CREATE TABLE IF NOT EXISTS system_programs (
    code VARCHAR(64) PRIMARY KEY,
    parent_code VARCHAR(64) REFERENCES system_programs(code),
    route_path VARCHAR(160) NOT NULL,
    query_params_json TEXT NOT NULL DEFAULT '{}',
    default_label VARCHAR(120) NOT NULL,
    default_short_label VARCHAR(40),
    default_icon VARCHAR(50) NOT NULL DEFAULT 'list',
    test_id VARCHAR(80) NOT NULL,
    exact_route BOOLEAN NOT NULL DEFAULT FALSE,
    module VARCHAR(40) NOT NULL,
    sort_order INT NOT NULL DEFAULT 100,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS program_permissions (
    program_code VARCHAR(64) NOT NULL REFERENCES system_programs(code) ON DELETE CASCADE,
    permission_code VARCHAR(100) NOT NULL,
    relation_type VARCHAR(24) NOT NULL DEFAULT 'REQUIRED_ACCESS',
    PRIMARY KEY (program_code, permission_code)
);

CREATE TABLE IF NOT EXISTS vertical_programs (
    vertical_code VARCHAR(40) NOT NULL,
    program_code VARCHAR(64) NOT NULL REFERENCES system_programs(code) ON DELETE CASCADE,
    is_default_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (vertical_code, program_code)
);

CREATE TABLE IF NOT EXISTS tenant_program_overrides (
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    program_code VARCHAR(64) NOT NULL REFERENCES system_programs(code) ON DELETE CASCADE,
    effect VARCHAR(16) NOT NULL,
    reason VARCHAR(255),
    updated_by_admin_id UUID,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (tenant_id, program_code)
);

CREATE TABLE IF NOT EXISTS tenant_menu_overrides (
    tenant_id UUID PRIMARY KEY REFERENCES tenants(id) ON DELETE CASCADE,
    menu_sections JSONB NOT NULL,
    updated_by_admin_id UUID,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Semilla inicial de Programas reales del ERP
INSERT INTO system_programs (code, parent_code, route_path, query_params_json, default_label, default_short_label, default_icon, test_id, exact_route, module, sort_order, is_active) VALUES
('POS_TERMINAL', NULL, '/pos', '{}', 'Punto de Venta (POS)', 'POS', 'pos-terminal', 'nav-pos', FALSE, 'POS', 10, TRUE),
('POS_KDS', 'POS_TERMINAL', '/pos', '{"view":"kds"}', 'Monitor de Cocina (KDS)', 'KDS', 'chef-hat', 'nav-pos-kds', FALSE, 'POS', 15, TRUE),
('CASH_CONTROL', NULL, '/cash-control', '{}', 'Control de Caja', 'Caja', 'wallet-money', 'nav-cash-control', FALSE, 'FINANCE', 20, TRUE),
('CRM_CUSTOMERS', NULL, '/customers', '{}', 'Clientes', 'Clientes', 'id-card', 'nav-customers', FALSE, 'CRM', 30, TRUE),
('SUBSCRIPTIONS_PLANS', NULL, '/subscriptions/plans', '{}', 'Planes y Triggers', 'Planes', 'fitness', 'nav-gym-plans', FALSE, 'SUBSCRIPTIONS', 40, TRUE),
('ACCESS_RECEPTION', NULL, '/subscriptions/reception', '{}', 'Recepción y Vigencias', 'Recepción', 'how-to-reg', 'nav-gym-reception', FALSE, 'ACCESS', 45, TRUE),
('ACCESS_KIOSK', NULL, '/subscriptions/kiosk', '{}', 'Kiosco de Acceso', 'Kiosco', 'qr-code', 'nav-gym-kiosk', FALSE, 'ACCESS', 50, TRUE),
('CATALOG_ITEMS', NULL, '/catalog', '{"tab":"dishes"}', 'Productos / Servicios', 'Catálogo', 'chef-hat', 'nav-catalog-dishes', FALSE, 'CATALOG', 60, TRUE),
('CATALOG_MENUS', 'CATALOG_ITEMS', '/catalog', '{"tab":"menus"}', 'Menús / Listas de Venta', 'Menús', 'calendar', 'nav-catalog-menus', FALSE, 'CATALOG', 61, TRUE),
('CATALOG_COMBOS', 'CATALOG_ITEMS', '/catalog', '{"tab":"combos"}', 'Combos', 'Combos', 'grid', 'nav-catalog-combos', FALSE, 'CATALOG', 62, TRUE),
('CATALOG_MODIFIERS', 'CATALOG_ITEMS', '/catalog', '{"tab":"modifiers"}', 'Complementos', 'Compl.', 'tune', 'nav-catalog-modifiers', FALSE, 'CATALOG', 63, TRUE),
('CATALOG_CATEGORIES', 'CATALOG_ITEMS', '/catalog', '{"tab":"categories"}', 'Categorías', 'Categ.', 'tag', 'nav-catalog-categories', FALSE, 'CATALOG', 64, TRUE),
('CATALOG_RECIPES', 'CATALOG_ITEMS', '/catalog', '{"tab":"ingredients"}', 'Insumos / Materias Primas', 'Insumos', 'box-minimalistic', 'nav-catalog-ingredients', FALSE, 'CATALOG', 65, TRUE),
('CATALOG_RULES', 'CATALOG_ITEMS', '/catalog', '{"tab":"rules"}', 'Reglas de Precios', 'Reglas', 'bolt', 'nav-catalog-rules', FALSE, 'CATALOG', 66, TRUE),
('INVENTORY_STOCK', NULL, '/inventory', '{"tab":"stock"}', 'Stock Actual', 'Inventario', 'box-minimalistic', 'nav-inventory-stock', FALSE, 'INVENTORY', 70, TRUE),
('INVENTORY_BATCH_LOAD', 'INVENTORY_STOCK', '/inventory', '{"tab":"batch-load"}', 'Cargar Compra / Lotes', 'Compras', 'box-minimalistic', 'nav-inventory-batch-load', FALSE, 'INVENTORY', 71, TRUE),
('INVENTORY_BATCH_HISTORY', 'INVENTORY_STOCK', '/inventory', '{"tab":"batch-history"}', 'Bitácora de Lotes', 'Lotes', 'receipt-list', 'nav-inventory-batch-history', FALSE, 'INVENTORY', 72, TRUE),
('INVENTORY_KARDEX', 'INVENTORY_STOCK', '/inventory', '{"tab":"kardex"}', 'Movimientos y Kardex', 'Kardex', 'list', 'nav-inventory-kardex', FALSE, 'INVENTORY', 73, TRUE),
('FINANCE_REPORTS', NULL, '/finance', '{}', 'Finanzas y Arqueos', 'Finanzas', 'chart-square', 'nav-finance', FALSE, 'FINANCE', 80, TRUE),
('COMPANY_BRANCHES', NULL, '/company', '{}', 'Empresa y Sucursales', 'Empresa', 'buildings-2', 'nav-company', FALSE, 'ADMIN', 90, TRUE),
('USERS_MANAGEMENT', NULL, '/users', '{}', 'Gestión de Personal', 'Personal', 'users-group', 'nav-users', TRUE, 'ADMIN', 100, TRUE),
('ROLES_PRIVILEGES', NULL, '/users/roles', '{}', 'Roles y Privilegios', 'Roles', 'shield-user', 'nav-roles', FALSE, 'ADMIN', 105, TRUE),
('SETTINGS_PARAMETERS', NULL, '/settings/parameters', '{}', 'Parámetros del Sistema', 'Parám.', 'settings', 'nav-parameters', FALSE, 'CONFIG', 110, TRUE),
('SETTINGS_REPORTING', NULL, '/settings/reporting', '{}', 'Reportería y Comprobantes', 'Tickets', 'receipt-list', 'nav-reporting', FALSE, 'CONFIG', 115, TRUE),
('HELP_WIKI', NULL, '/help/wiki', '{}', 'Centro de Ayuda / Wiki', 'Wiki', 'book-open', 'nav-help-wiki', FALSE, 'HELP', 120, TRUE)
ON CONFLICT (code) DO NOTHING;

-- 4. Puente N:M Programa -> Recursos (39 permisos de SystemPermissions)
INSERT INTO program_permissions (program_code, permission_code, relation_type) VALUES
('POS_TERMINAL', 'pos:access', 'REQUIRED_ACCESS'),
('POS_TERMINAL', 'pos:order_create', 'OPTIONAL_ACTION'),
('POS_TERMINAL', 'pos:discount_apply', 'OPTIONAL_ACTION'),
('POS_TERMINAL', 'pos:void_item', 'OPTIONAL_ACTION'),
('POS_TERMINAL', 'pos:price_override', 'OPTIONAL_ACTION'),
('POS_KDS', 'pos:kds', 'REQUIRED_ACCESS'),
('CASH_CONTROL', 'finance:shifts', 'REQUIRED_ACCESS'),
('CASH_CONTROL', 'finance:expenses_create', 'OPTIONAL_ACTION'),
('CRM_CUSTOMERS', 'customers:read', 'REQUIRED_ACCESS'),
('CRM_CUSTOMERS', 'customers:write', 'OPTIONAL_ACTION'),
('SUBSCRIPTIONS_PLANS', 'subscription_plans:read', 'REQUIRED_ACCESS'),
('SUBSCRIPTIONS_PLANS', 'subscription_plans:write', 'OPTIONAL_ACTION'),
('ACCESS_RECEPTION', 'access:checkin', 'REQUIRED_ACCESS'),
('ACCESS_RECEPTION', 'subscriptions:read', 'REQUIRED_ACCESS'),
('ACCESS_RECEPTION', 'subscriptions:manage', 'OPTIONAL_ACTION'),
('ACCESS_RECEPTION', 'subscriptions:freeze', 'OPTIONAL_ACTION'),
('ACCESS_RECEPTION', 'subscriptions:cancel_used', 'OPTIONAL_ACTION'),
('ACCESS_RECEPTION', 'access:live_feed', 'OPTIONAL_ACTION'),
('ACCESS_RECEPTION', 'access:logs_read', 'OPTIONAL_ACTION'),
('ACCESS_KIOSK', 'access:checkin_kiosk', 'REQUIRED_ACCESS'),
('CATALOG_ITEMS', 'catalog:read', 'REQUIRED_ACCESS'),
('CATALOG_ITEMS', 'catalog:write', 'OPTIONAL_ACTION'),
('CATALOG_MENUS', 'catalog:read', 'REQUIRED_ACCESS'),
('CATALOG_MENUS', 'catalog:write', 'OPTIONAL_ACTION'),
('CATALOG_COMBOS', 'catalog:read', 'REQUIRED_ACCESS'),
('CATALOG_COMBOS', 'catalog:write', 'OPTIONAL_ACTION'),
('CATALOG_MODIFIERS', 'catalog:read', 'REQUIRED_ACCESS'),
('CATALOG_MODIFIERS', 'catalog:write', 'OPTIONAL_ACTION'),
('CATALOG_CATEGORIES', 'catalog:read', 'REQUIRED_ACCESS'),
('CATALOG_CATEGORIES', 'catalog:write', 'OPTIONAL_ACTION'),
('CATALOG_RECIPES', 'catalog:read', 'REQUIRED_ACCESS'),
('CATALOG_RECIPES', 'catalog:write', 'OPTIONAL_ACTION'),
('CATALOG_RULES', 'catalog:read', 'REQUIRED_ACCESS'),
('CATALOG_RULES', 'catalog:write', 'OPTIONAL_ACTION'),
('INVENTORY_STOCK', 'inventory:read', 'REQUIRED_ACCESS'),
('INVENTORY_STOCK', 'inventory:stock_initial', 'OPTIONAL_ACTION'),
('INVENTORY_STOCK', 'inventory:adjust', 'OPTIONAL_ACTION'),
('INVENTORY_BATCH_LOAD', 'inventory:read', 'REQUIRED_ACCESS'),
('INVENTORY_BATCH_LOAD', 'inventory:purchase', 'OPTIONAL_ACTION'),
('INVENTORY_BATCH_HISTORY', 'inventory:read', 'REQUIRED_ACCESS'),
('INVENTORY_KARDEX', 'inventory:read', 'REQUIRED_ACCESS'),
('FINANCE_REPORTS', 'finance:reports', 'REQUIRED_ACCESS'),
('FINANCE_REPORTS', 'finance:shifts_supervisor', 'OPTIONAL_ACTION'),
('FINANCE_REPORTS', 'finance:expenses_approve', 'OPTIONAL_ACTION'),
('FINANCE_REPORTS', 'reports:view', 'OPTIONAL_ACTION'),
('COMPANY_BRANCHES', 'company:read', 'REQUIRED_ACCESS'),
('COMPANY_BRANCHES', 'company:write', 'OPTIONAL_ACTION'),
('COMPANY_BRANCHES', 'branches:read', 'REQUIRED_ACCESS'),
('COMPANY_BRANCHES', 'branches:write', 'OPTIONAL_ACTION'),
('USERS_MANAGEMENT', 'users:read', 'REQUIRED_ACCESS'),
('USERS_MANAGEMENT', 'users:write', 'OPTIONAL_ACTION'),
('ROLES_PRIVILEGES', 'roles:manage', 'REQUIRED_ACCESS'),
('ROLES_PRIVILEGES', 'users:read', 'REQUIRED_ACCESS'),
('SETTINGS_PARAMETERS', 'settings:read', 'REQUIRED_ACCESS'),
('SETTINGS_PARAMETERS', 'settings:write', 'OPTIONAL_ACTION'),
('SETTINGS_REPORTING', 'settings:read', 'REQUIRED_ACCESS'),
('SETTINGS_REPORTING', 'settings:write', 'OPTIONAL_ACTION')
ON CONFLICT (program_code, permission_code) DO NOTHING;

-- 5. Programas base heredados por Plantilla de Rubro
INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled) VALUES
-- RESTAURANT
('RESTAURANT', 'POS_TERMINAL', TRUE),
('RESTAURANT', 'POS_KDS', TRUE),
('RESTAURANT', 'CASH_CONTROL', TRUE),
('RESTAURANT', 'CRM_CUSTOMERS', TRUE),
('RESTAURANT', 'CATALOG_ITEMS', TRUE),
('RESTAURANT', 'CATALOG_MENUS', TRUE),
('RESTAURANT', 'CATALOG_COMBOS', TRUE),
('RESTAURANT', 'CATALOG_MODIFIERS', TRUE),
('RESTAURANT', 'CATALOG_CATEGORIES', TRUE),
('RESTAURANT', 'CATALOG_RECIPES', TRUE),
('RESTAURANT', 'CATALOG_RULES', TRUE),
('RESTAURANT', 'INVENTORY_STOCK', TRUE),
('RESTAURANT', 'INVENTORY_BATCH_LOAD', TRUE),
('RESTAURANT', 'INVENTORY_BATCH_HISTORY', TRUE),
('RESTAURANT', 'INVENTORY_KARDEX', TRUE),
('RESTAURANT', 'FINANCE_REPORTS', TRUE),
('RESTAURANT', 'COMPANY_BRANCHES', TRUE),
('RESTAURANT', 'USERS_MANAGEMENT', TRUE),
('RESTAURANT', 'ROLES_PRIVILEGES', TRUE),
('RESTAURANT', 'SETTINGS_PARAMETERS', TRUE),
('RESTAURANT', 'SETTINGS_REPORTING', TRUE),
('RESTAURANT', 'HELP_WIKI', TRUE),
-- GYM
('GYM', 'POS_TERMINAL', TRUE),
('GYM', 'CASH_CONTROL', TRUE),
('GYM', 'CRM_CUSTOMERS', TRUE),
('GYM', 'SUBSCRIPTIONS_PLANS', TRUE),
('GYM', 'ACCESS_RECEPTION', TRUE),
('GYM', 'ACCESS_KIOSK', TRUE),
('GYM', 'CATALOG_ITEMS', TRUE),
('GYM', 'CATALOG_COMBOS', TRUE),
('GYM', 'CATALOG_CATEGORIES', TRUE),
('GYM', 'CATALOG_RULES', TRUE),
('GYM', 'INVENTORY_STOCK', TRUE),
('GYM', 'INVENTORY_BATCH_LOAD', TRUE),
('GYM', 'INVENTORY_BATCH_HISTORY', TRUE),
('GYM', 'INVENTORY_KARDEX', TRUE),
('GYM', 'FINANCE_REPORTS', TRUE),
('GYM', 'COMPANY_BRANCHES', TRUE),
('GYM', 'USERS_MANAGEMENT', TRUE),
('GYM', 'ROLES_PRIVILEGES', TRUE),
('GYM', 'SETTINGS_PARAMETERS', TRUE),
('GYM', 'SETTINGS_REPORTING', TRUE),
('GYM', 'HELP_WIKI', TRUE),
-- RETAIL
('RETAIL', 'POS_TERMINAL', TRUE),
('RETAIL', 'CASH_CONTROL', TRUE),
('RETAIL', 'CRM_CUSTOMERS', TRUE),
('RETAIL', 'CATALOG_ITEMS', TRUE),
('RETAIL', 'CATALOG_COMBOS', TRUE),
('RETAIL', 'CATALOG_CATEGORIES', TRUE),
('RETAIL', 'CATALOG_RULES', TRUE),
('RETAIL', 'INVENTORY_STOCK', TRUE),
('RETAIL', 'INVENTORY_BATCH_LOAD', TRUE),
('RETAIL', 'INVENTORY_BATCH_HISTORY', TRUE),
('RETAIL', 'INVENTORY_KARDEX', TRUE),
('RETAIL', 'FINANCE_REPORTS', TRUE),
('RETAIL', 'COMPANY_BRANCHES', TRUE),
('RETAIL', 'USERS_MANAGEMENT', TRUE),
('RETAIL', 'ROLES_PRIVILEGES', TRUE),
('RETAIL', 'SETTINGS_PARAMETERS', TRUE),
('RETAIL', 'SETTINGS_REPORTING', TRUE),
('RETAIL', 'HELP_WIKI', TRUE)
ON CONFLICT (vertical_code, program_code) DO NOTHING;
