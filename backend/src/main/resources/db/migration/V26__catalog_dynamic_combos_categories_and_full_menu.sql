-- ============================================================================
-- V26__catalog_dynamic_combos_categories_and_full_menu.sql
-- Combos dinámicos por categoría real (0..*), complementos en combos,
-- materialización de Carta Completa (FULL_CATALOG), menús por día de semana
-- y tiempos de menú opcionales (PB-061 / PB-079 / PB-050).
-- ============================================================================

-- 1. Bloques dinámicos por categoría real y cardinalidad libre (0..*) en combo_items
ALTER TABLE combo_items
    ADD COLUMN IF NOT EXISTS category_id UUID REFERENCES categories(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS min_selections INT NOT NULL DEFAULT 1 CHECK (min_selections >= 0),
    ADD COLUMN IF NOT EXISTS max_selections INT NOT NULL DEFAULT 1 CHECK (max_selections >= 0);

UPDATE combo_items
SET min_selections = 0
WHERE is_required = FALSE AND min_selections = 1;

ALTER TABLE combo_items
    ALTER COLUMN course_type DROP NOT NULL;

DO $$
DECLARE
    constraint_rec RECORD;
BEGIN
    FOR constraint_rec IN
        SELECT c.conname
        FROM pg_constraint c
        JOIN pg_class t ON c.conrelid = t.oid
        JOIN pg_namespace n ON n.oid = t.relnamespace
        WHERE t.relname = 'combo_items'
          AND n.nspname = current_schema()
          AND c.contype = 'c'
          AND pg_get_constraintdef(c.oid) LIKE '%selection_source%'
    LOOP
        EXECUTE format('ALTER TABLE combo_items DROP CONSTRAINT IF EXISTS %I', constraint_rec.conname);
    END LOOP;

    ALTER TABLE combo_items
        ADD CONSTRAINT chk_combo_items_selection_source
            CHECK (selection_source IN ('FIXED', 'SPECIFIC_OPTIONS', 'CATEGORY', 'MENU_COURSE'));
END $$;

CREATE INDEX IF NOT EXISTS idx_combo_items_category
    ON combo_items(category_id)
    WHERE category_id IS NOT NULL;

-- 2. Grupos de complementos/modificadores asociados a combos
CREATE TABLE IF NOT EXISTS combo_modifier_groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    combo_id UUID NOT NULL REFERENCES combos(id) ON DELETE CASCADE,
    group_id UUID NOT NULL REFERENCES modifier_groups(id) ON DELETE CASCADE,
    sort_order INT NOT NULL DEFAULT 0,
    CONSTRAINT uq_combo_modifier_group UNIQUE (combo_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_combo_modifier_groups_combo
    ON combo_modifier_groups(combo_id);

-- 3. Materialización de Carta Completa (FULL_CATALOG) y menú predeterminado por día en daily_menus
ALTER TABLE daily_menus
    ADD COLUMN IF NOT EXISTS is_full_catalog BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS default_day_of_week VARCHAR(20);

CREATE UNIQUE INDEX IF NOT EXISTS uq_daily_menus_default_day
    ON daily_menus(tenant_id, COALESCE(branch_id, '00000000-0000-0000-0000-000000000000'::uuid), default_day_of_week)
    WHERE default_day_of_week IS NOT NULL AND is_active = TRUE;

-- 4. Precios por menú (override_price) y course_type opcional en daily_menu_items y shift_menu_items
ALTER TABLE daily_menu_items
    ADD COLUMN IF NOT EXISTS override_price NUMERIC(12,2);

ALTER TABLE daily_menu_items
    ALTER COLUMN course_type DROP NOT NULL;

ALTER TABLE shift_menu_items
    ALTER COLUMN course_type DROP NOT NULL;
