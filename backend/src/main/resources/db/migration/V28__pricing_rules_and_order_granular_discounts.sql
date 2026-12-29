-- ============================================================================
-- V28__pricing_rules_and_order_granular_discounts.sql
-- Motor de Precios Condicionales, Descuentos Granulares y Precio Libre
-- Requerimientos: PB-073 (TASK-714) y PB-074 (TASK-715)
-- ============================================================================

-- 1. Tabla de reglas de precios condicionales
CREATE TABLE IF NOT EXISTS pricing_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    rule_type VARCHAR(35) NOT NULL CHECK (rule_type IN ('PRODUCT_COMBINATION', 'QUANTITY_THRESHOLD', 'ORDER_SUBTOTAL_THRESHOLD')),
    conditions_json TEXT NOT NULL,
    start_date DATE,
    end_date DATE,
    start_time TIME,
    end_time TIME,
    discount_type VARCHAR(25) NOT NULL CHECK (discount_type IN ('FIXED', 'PERCENTAGE', 'SPECIAL_PRICE')),
    discount_value NUMERIC(12, 2) NOT NULL CHECK (discount_value >= 0),
    target_scope VARCHAR(20) NOT NULL DEFAULT 'ORDER' CHECK (target_scope IN ('ORDER', 'MATCHED_ITEMS')),
    auto_apply BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_pricing_rules_tenant_branch ON pricing_rules(tenant_id, branch_id);
CREATE INDEX IF NOT EXISTS idx_pricing_rules_active ON pricing_rules(tenant_id, is_active);

-- 2. Soporte de descuentos granulares y precio libre en líneas de comanda (order_items)
ALTER TABLE order_items ADD COLUMN IF NOT EXISTS original_unit_price NUMERIC(12, 2);
ALTER TABLE order_items ADD COLUMN IF NOT EXISTS discount_type VARCHAR(20) NOT NULL DEFAULT 'NONE';
ALTER TABLE order_items ADD COLUMN IF NOT EXISTS discount_value NUMERIC(12, 2) NOT NULL DEFAULT 0;
ALTER TABLE order_items ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0;
ALTER TABLE order_items ADD COLUMN IF NOT EXISTS price_overridden BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE order_items ADD COLUMN IF NOT EXISTS applied_rule_id UUID REFERENCES pricing_rules(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_order_items_applied_rule ON order_items(applied_rule_id);

-- 3. Soporte de totales brutos/netos y descuentos en cabecera de orden (orders)
ALTER TABLE orders ADD COLUMN IF NOT EXISTS subtotal_before_discounts NUMERIC(12, 2);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS item_discounts_total NUMERIC(12, 2) NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS order_discount_type VARCHAR(20) NOT NULL DEFAULT 'NONE';
ALTER TABLE orders ADD COLUMN IF NOT EXISTS order_discount_value NUMERIC(12, 2) NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS order_discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS applied_rule_ids TEXT;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS price_override_by UUID REFERENCES app_users(id) ON DELETE SET NULL;

-- 4. Registro de permiso en catálogo maestro y asignación idempotente a roles
INSERT INTO permissions (code, name, description, module)
VALUES (
    'pos:price_override',
    'Sobrescribir Precios Manualmente (Precio Libre)',
    'Permite modificar el precio unitario final de ítems y comanda en POS',
    'POS'
)
ON CONFLICT (code) DO NOTHING;

-- Seed idempotente en role_permissions para roles de sistema administradores y gerentes existentes
INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, 'pos:price_override'
FROM roles r
WHERE r.code IN ('ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN')
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission = 'pos:price_override'
  );
