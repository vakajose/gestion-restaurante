ALTER TABLE dishes ADD COLUMN IF NOT EXISTS sort_order INTEGER NOT NULL DEFAULT 100;
ALTER TABLE combos ADD COLUMN IF NOT EXISTS sort_order INTEGER NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_dishes_tenant_pos_order
    ON dishes (tenant_id, sort_order, name)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_dishes_tenant_cat_pos_order
    ON dishes (tenant_id, category_id, sort_order, name)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_combos_tenant_pos_order
    ON combos (tenant_id, sort_order, name)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_combos_tenant_cat_pos_order
    ON combos (tenant_id, category_id, sort_order, name)
    WHERE deleted_at IS NULL;
