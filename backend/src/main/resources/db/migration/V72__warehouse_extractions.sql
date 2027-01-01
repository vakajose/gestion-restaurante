-- TASK-1128 etapa 5: extracción de almacén al mostrador con autorización.

ALTER TABLE kardex_movements ADD COLUMN IF NOT EXISTS cash_shift_id UUID;
ALTER TABLE kardex_movements ADD COLUMN IF NOT EXISTS authorization_id UUID;

CREATE INDEX IF NOT EXISTS idx_kardex_movements_shift
    ON kardex_movements (tenant_id, cash_shift_id) WHERE cash_shift_id IS NOT NULL;

INSERT INTO permissions (code, name, description, module) VALUES
('inventory:extraction_request', 'Pedir Extracciones de Almacén', 'Permite pedir que se pasen productos del almacén al mostrador', 'INVENTORY')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, 'inventory:extraction_request'
FROM roles r
WHERE r.tenant_id IS NOT NULL
  AND r.code IN ('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER', 'CASHIER')
ON CONFLICT (role_id, permission) DO NOTHING;
