-- ============================================================================
-- V32__default_general_category_and_multi_menu_sessions.sql
-- TASK-811: Categoría predeterminada "General" en todos los tenants, días
-- predeterminados múltiples por menú (max 1 menú/día por alcance) y jornadas
-- operativas con N menús compatibles sin superposición.
-- ============================================================================

-- 1. Backfill idempotente de categoría real "General" (sort_order = 0)
DO $$
DECLARE
    t_rec RECORD;
    resolved_prefix VARCHAR(10);
    suffix_idx INT;
BEGIN
    FOR t_rec IN
        SELECT id
        FROM tenants
        WHERE NOT EXISTS (
            SELECT 1
            FROM categories c
            WHERE c.tenant_id = tenants.id
              AND LOWER(TRIM(c.name)) = 'general'
        )
    LOOP
        resolved_prefix := 'GEN';
        suffix_idx := 0;
        WHILE EXISTS (
            SELECT 1
            FROM categories c
            WHERE c.tenant_id = t_rec.id
              AND UPPER(c.code_prefix) = resolved_prefix
        ) LOOP
            IF suffix_idx < 10 THEN
                resolved_prefix := 'GN' || suffix_idx::text;
                suffix_idx := suffix_idx + 1;
            ELSE
                resolved_prefix := 'G' || UPPER(SUBSTR(REPLACE(t_rec.id::text, '-', ''), 1, 5));
                EXIT;
            END IF;
        END LOOP;

        INSERT INTO categories (id, tenant_id, name, icon, sort_order, code_prefix, created_at)
        VALUES (gen_random_uuid(), t_rec.id, 'General', '🍽️', 0, resolved_prefix, NOW());
    END LOOP;
END $$;

-- 2. Múltiples días predeterminados por menú (máximo 1 menú predeterminado por día/sucursal)
DROP INDEX IF EXISTS uq_daily_menus_default_day;

CREATE TABLE IF NOT EXISTS daily_menu_default_days (
    daily_menu_id UUID NOT NULL REFERENCES daily_menus(id) ON DELETE CASCADE,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    day_of_week VARCHAR(20) NOT NULL,
    PRIMARY KEY (daily_menu_id, day_of_week)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_daily_menu_default_days_scope
    ON daily_menu_default_days (
        tenant_id,
        COALESCE(branch_id, '00000000-0000-0000-0000-000000000000'::uuid),
        day_of_week
    );

INSERT INTO daily_menu_default_days (daily_menu_id, tenant_id, branch_id, day_of_week)
SELECT id, tenant_id, branch_id, UPPER(TRIM(default_day_of_week))
FROM daily_menus
WHERE default_day_of_week IS NOT NULL
  AND TRIM(default_day_of_week) <> ''
  AND is_active = TRUE
ON CONFLICT DO NOTHING;

-- 3. N menús compatibles por Jornada Operativa (BranchServiceSession)
CREATE TABLE IF NOT EXISTS branch_service_session_menus (
    session_id UUID NOT NULL REFERENCES branch_service_sessions(id) ON DELETE CASCADE,
    daily_menu_id UUID NOT NULL REFERENCES daily_menus(id) ON DELETE CASCADE,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (session_id, daily_menu_id)
);

CREATE INDEX IF NOT EXISTS idx_branch_service_session_menus_menu
    ON branch_service_session_menus(daily_menu_id);

INSERT INTO branch_service_session_menus (session_id, daily_menu_id, sort_order)
SELECT id, daily_menu_id, 0
FROM branch_service_sessions
WHERE daily_menu_id IS NOT NULL
ON CONFLICT DO NOTHING;
