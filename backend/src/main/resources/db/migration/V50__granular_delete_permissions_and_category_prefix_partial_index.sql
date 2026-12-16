-- TASK-1044 (PB-105 / ADR-0039): Permisos granulares *:delete (solo ADMIN_TENANT / SUPERADMIN por defecto) e índice único parcial en prefijo de categorías

-- 1. Registrar catálogo de permisos *:delete
INSERT INTO permissions (code, name, description, module) VALUES
('catalog:delete', 'Archivar Elementos de Catálogo', 'Permite enviar vendibles, combos, categorías, materias primas, complementos o listas a la Papelera', 'CATALOG'),
('inventory:delete', 'Archivar Ítems de Inventario', 'Permite enviar artículos de inventario a la Papelera tras evaluar impacto', 'INVENTORY'),
('customers:delete', 'Archivar Socios y Clientes', 'Permite archivar socios/clientes cancelando suscripciones vigentes y liberando credenciales RFID', 'CUSTOMERS'),
('subscriptions:delete', 'Archivar Planes de Membresía', 'Permite enviar planes de suscripción sin membresías vigentes a la Papelera', 'SUBSCRIPTIONS'),
('coaches:delete', 'Archivar Coaches y Colaboradores', 'Permite enviar coaches sin comisiones pendientes a la Papelera', 'COACHES'),
('pricing:delete', 'Archivar Reglas y Promociones', 'Permite enviar reglas de precios y promociones comerciales a la Papelera', 'CATALOG'),
('users:delete', 'Archivar Personal y Colaboradores', 'Permite enviar usuarios de la empresa a la Papelera', 'ADMIN'),
('roles:delete', 'Archivar Roles Personalizados', 'Permite enviar roles personalizados a la Papelera tras reasignar usuarios', 'ADMIN'),
('reporting:delete', 'Archivar Plantillas de Impresión', 'Permite enviar plantillas personalizadas de impresión a la Papelera', 'CONFIG')
ON CONFLICT (code) DO NOTHING;

-- 2. Asignar todos los *:delete únicamente a ADMIN_TENANT / SUPERADMIN por defecto (idempotente)
INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, p.code
FROM roles r
CROSS JOIN permissions p
WHERE r.code IN ('ADMIN_TENANT', 'SUPERADMIN')
  AND p.code IN (
      'catalog:delete',
      'inventory:delete',
      'customers:delete',
      'subscriptions:delete',
      'coaches:delete',
      'pricing:delete',
      'users:delete',
      'roles:delete',
      'reporting:delete'
  )
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission = p.code
  );

-- 3. Convertir uq_categories_tenant_prefix en índice único parcial (WHERE deleted_at IS NULL) para permitir reutilizar prefijo tras archivo y bloquear colisión al restaurar
ALTER TABLE categories DROP CONSTRAINT IF EXISTS uq_categories_tenant_prefix;
CREATE UNIQUE INDEX IF NOT EXISTS uq_categories_tenant_prefix
    ON categories (tenant_id, code_prefix)
    WHERE deleted_at IS NULL;
