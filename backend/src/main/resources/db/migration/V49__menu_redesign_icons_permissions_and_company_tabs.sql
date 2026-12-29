-- TASK-1049 (PB-108 / ADR-0040): Saneamiento de iconos SVG, permisos de Gimnasio, consolidación /company por pestañas y permiso company:recycle_bin

-- 1. Registrar permiso granular company:recycle_bin y asignarlo solo a ADMIN_TENANT / SUPERADMIN por defecto
INSERT INTO permissions (code, name, description, module)
VALUES (
    'company:recycle_bin',
    'Acceder a la Papelera y Restaurar',
    'Permite consultar registros archivados y restaurarlos desde Empresa',
    'ADMIN'
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, tenant_id, role_id, permission)
SELECT gen_random_uuid(), r.tenant_id, r.id, 'company:recycle_bin'
FROM roles r
WHERE r.code IN ('ADMIN_TENANT', 'SUPERADMIN')
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission = 'company:recycle_bin'
  );

-- 2. Actualizar rutas/iconos de system_programs y registrar COMPANY_RECYCLE_BIN
UPDATE system_programs
SET query_params_json = '{"tab":"company"}',
    default_icon = 'buildings-2'
WHERE code = 'COMPANY_BRANCHES';

UPDATE system_programs
SET parent_code = 'COMPANY_BRANCHES',
    route_path = '/company',
    query_params_json = '{"tab":"users"}',
    default_icon = 'users-group',
    exact_route = FALSE
WHERE code = 'USERS_MANAGEMENT';

UPDATE system_programs
SET parent_code = 'COMPANY_BRANCHES',
    route_path = '/company',
    query_params_json = '{"tab":"roles"}',
    default_icon = 'shield-user',
    exact_route = FALSE
WHERE code = 'ROLES_PRIVILEGES';

UPDATE system_programs
SET default_icon = 'tune'
WHERE code = 'SETTINGS_PARAMETERS';

INSERT INTO system_programs (
    code, parent_code, route_path, query_params_json, default_label, default_short_label,
    default_icon, test_id, exact_route, module, sort_order, is_active
) VALUES (
    'COMPANY_RECYCLE_BIN', 'COMPANY_BRANCHES', '/company', '{"tab":"trash"}',
    'Papelera', 'Papelera', 'trash-bin', 'nav-company-trash', FALSE, 'ADMIN', 108, TRUE
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO program_permissions (program_code, permission_code, relation_type)
VALUES ('COMPANY_RECYCLE_BIN', 'company:recycle_bin', 'REQUIRED_ACCESS')
ON CONFLICT (program_code, permission_code) DO NOTHING;

INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled) VALUES
('RESTAURANT', 'COMPANY_RECYCLE_BIN', TRUE),
('GYM', 'COMPANY_RECYCLE_BIN', TRUE),
('RETAIL', 'COMPANY_RECYCLE_BIN', TRUE)
ON CONFLICT (vertical_code, program_code) DO NOTHING;

-- 3. Sanear iconos inválidos y permisos erróneos en perfiles de rubro ya persistidos
UPDATE vertical_profiles
SET menu_sections_json = REPLACE(
        REPLACE(
            REPLACE(
                REPLACE(
                    REPLACE(
                        REPLACE(
                            REPLACE(
                                REPLACE(
                                    REPLACE(
                                        REPLACE(
                                            menu_sections_json,
                                            '"icon":"chart-bar"', '"icon":"chart-square"'
                                        ),
                                        '"icon":"box-archive"', '"icon":"box-minimalistic"'
                                    ),
                                    '"icon":"building"', '"icon":"buildings-2"'
                                ),
                                '"icon":"users"', '"icon":"users-group"'
                            ),
                            '"finance:read"', '"finance:reports"'
                        ),
                        '"inventory:write"', '"inventory:adjust"'
                    ),
                    '"parameters:read"', '"settings:read"'
                ),
                '"parameters:write"', '"settings:write"'
            ),
            '"reporting:read"', '"settings:read"'
        ),
        '"reporting:write"', '"settings:write"'
    ),
    updated_at = NOW();
