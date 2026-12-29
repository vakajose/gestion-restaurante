-- TASK-916: Listas de Venta declarativas (INCLUDE / EXCLUDE) y reglas por lote (Categoría / Tipado)
ALTER TABLE daily_menus
    ADD COLUMN IF NOT EXISTS selection_mode VARCHAR(20) NOT NULL DEFAULT 'INCLUDE';

CREATE TABLE IF NOT EXISTS daily_menu_rules (
    id UUID PRIMARY KEY,
    menu_id UUID NOT NULL REFERENCES daily_menus(id) ON DELETE CASCADE,
    rule_type VARCHAR(30) NOT NULL,
    target_value VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_daily_menu_rules_menu_id ON daily_menu_rules(menu_id);
