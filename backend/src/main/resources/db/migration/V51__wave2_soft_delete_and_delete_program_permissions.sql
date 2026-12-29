-- ============================================================================
-- V51__wave2_soft_delete_and_delete_program_permissions.sql
-- TASK-1045 (PB-105 / ADR-0039 Oleada 2): Columnas deleted_at / deleted_by e
-- índices parciales en membership_plans, customers, coaches, pricing_rules y
-- promotions, índice único parcial en CI/NIT de clientes y mapeo de permisos
-- granulares *:delete en program_permissions.
-- ============================================================================

ALTER TABLE membership_plans
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

CREATE INDEX IF NOT EXISTS idx_membership_plans_tenant_active_deleted
    ON membership_plans (tenant_id)
    WHERE deleted_at IS NULL;

ALTER TABLE customers
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

CREATE INDEX IF NOT EXISTS idx_customers_tenant_deleted
    ON customers (tenant_id)
    WHERE deleted_at IS NULL;

DROP INDEX IF EXISTS uq_customers_tenant_document;
CREATE UNIQUE INDEX uq_customers_tenant_document
    ON customers (tenant_id, UPPER(TRIM(document_number)))
    WHERE document_number IS NOT NULL AND TRIM(document_number) <> '' AND deleted_at IS NULL;

ALTER TABLE coaches
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

CREATE INDEX IF NOT EXISTS idx_coaches_tenant_deleted
    ON coaches (tenant_id)
    WHERE deleted_at IS NULL;

ALTER TABLE pricing_rules
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

CREATE INDEX IF NOT EXISTS idx_pricing_rules_tenant_deleted
    ON pricing_rules (tenant_id)
    WHERE deleted_at IS NULL;

ALTER TABLE promotions
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

CREATE INDEX IF NOT EXISTS idx_promotions_tenant_deleted
    ON promotions (tenant_id)
    WHERE deleted_at IS NULL;

INSERT INTO program_permissions (program_code, permission_code, relation_type)
SELECT v.program_code, v.permission_code, 'OPTIONAL_ACTION'
FROM (
    VALUES
        ('CATALOG_ITEMS', 'catalog:delete'),
        ('CATALOG_RULES', 'pricing:delete'),
        ('INVENTORY_STOCK', 'inventory:delete'),
        ('CRM_CUSTOMERS', 'customers:delete'),
        ('SUBSCRIPTIONS_PLANS', 'subscriptions:delete'),
        ('COACHES_MANAGEMENT', 'coaches:delete'),
        ('USERS_MANAGEMENT', 'users:delete'),
        ('ROLES_PRIVILEGES', 'roles:delete'),
        ('SETTINGS_REPORTING', 'reporting:delete')
) AS v(program_code, permission_code)
WHERE EXISTS (SELECT 1 FROM system_programs sp WHERE sp.code = v.program_code)
  AND EXISTS (SELECT 1 FROM permissions p WHERE p.code = v.permission_code)
ON CONFLICT (program_code, permission_code) DO NOTHING;
