-- Bloque 2 (OBS-032): Control de asignación manual sin pago mediante permiso granular y autorización de turno SUBSCRIPTION_UNPAID

ALTER TABLE shift_authorizations
    DROP CONSTRAINT IF EXISTS shift_authorizations_request_type_check;

ALTER TABLE shift_authorizations
    ADD CONSTRAINT shift_authorizations_request_type_check
        CHECK (request_type IN ('EXPENSE', 'ORDER_CANCELLATION', 'SUBSCRIPTION_UNPAID'));

INSERT INTO permissions (code, name, description, module)
VALUES (
    'subscriptions:assign_without_payment',
    'Asignar Suscripciones sin Pago en POS',
    'Permite activar suscripciones pagas manualmente sin registrar una venta ni solicitar autorización de supervisor',
    'SUBSCRIPTIONS'
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, 'subscriptions:assign_without_payment'
FROM roles r
WHERE r.code IN ('ADMIN_TENANT', 'SUPERADMIN')
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission = 'subscriptions:assign_without_payment'
  );

INSERT INTO program_permissions (program_code, permission_code, relation_type)
VALUES ('ACCESS_RECEPTION', 'subscriptions:assign_without_payment', 'OPTIONAL_ACTION')
ON CONFLICT (program_code, permission_code) DO NOTHING;
