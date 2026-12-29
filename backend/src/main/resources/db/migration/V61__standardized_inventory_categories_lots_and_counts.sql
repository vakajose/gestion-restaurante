-- ============================================================================
-- V61__standardized_inventory_categories_lots_and_counts.sql
-- Redefinicion Estandarizada de Inventario:
--   - Arbol de categorias (materialized_path, depth <= 5, herencia de politicas)
--   - Presentaciones / empaques multi-unidad (Caja x N)
--   - Lotes y vencimientos (FEFO / FIFO)
--   - Sesiones y lineas de conteo fisico agil
--   - Unificacion 100% inventory_item_id NOT NULL en branch_stock y kardex_movements
--   - Retiro cero-legacy de ingredients y catalog-ingredients
-- Referencias: PB-100, ADR-0044 (TASK-1074 / TASK-1075 / TASK-1076)
-- ============================================================================

-- 1. Nuevas tablas: inventory_categories, inventory_item_packagings, inventory_lots,
--    inventory_count_sessions e inventory_count_lines
CREATE TABLE IF NOT EXISTS inventory_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    parent_id UUID NULL REFERENCES inventory_categories(id) ON DELETE RESTRICT,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    materialized_path VARCHAR(500) NOT NULL,
    depth INT NOT NULL DEFAULT 0 CHECK (depth >= 0 AND depth <= 5),
    sort_order INT NOT NULL DEFAULT 0,
    default_item_nature VARCHAR(30) NULL CHECK (
        default_item_nature IS NULL OR default_item_nature IN (
            'MERCHANDISE', 'RAW_MATERIAL', 'PACKAGING', 'OPERATIONAL_SUPPLY'
        )
    ),
    default_track_lots BOOLEAN NULL,
    default_track_expiration BOOLEAN NULL,
    default_expiry_alert_days INT NULL CHECK (default_expiry_alert_days IS NULL OR default_expiry_alert_days >= 0),
    sku_prefix VARCHAR(20) NULL,
    account_asset_code VARCHAR(40) NULL,
    account_cogs_code VARCHAR(40) NULL,
    account_expense_code VARCHAR(40) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at TIMESTAMPTZ NULL,
    deleted_by UUID NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_inventory_categories_tenant_code
    ON inventory_categories(tenant_id, UPPER(code))
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_inventory_categories_path
    ON inventory_categories(tenant_id, materialized_path)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_inventory_categories_parent
    ON inventory_categories(tenant_id, parent_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS inventory_item_packagings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    inventory_item_id UUID NOT NULL REFERENCES inventory_items(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    factor_to_base NUMERIC(14, 4) NOT NULL CHECK (factor_to_base > 0),
    barcode VARCHAR(80) NULL,
    is_default_purchase BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_inventory_packaging_item_name UNIQUE (inventory_item_id, name)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_inventory_packaging_tenant_barcode
    ON inventory_item_packagings(tenant_id, UPPER(barcode))
    WHERE barcode IS NOT NULL AND TRIM(barcode) <> '' AND is_active = TRUE;

CREATE INDEX IF NOT EXISTS idx_inventory_packaging_item
    ON inventory_item_packagings(inventory_item_id);

CREATE TABLE IF NOT EXISTS inventory_lots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    inventory_item_id UUID NOT NULL REFERENCES inventory_items(id) ON DELETE RESTRICT,
    lot_code VARCHAR(80) NOT NULL,
    received_date DATE NOT NULL DEFAULT CURRENT_DATE,
    expiration_date DATE NULL,
    unit_cost NUMERIC(12, 4) NOT NULL DEFAULT 0 CHECK (unit_cost >= 0),
    initial_quantity NUMERIC(14, 4) NOT NULL CHECK (initial_quantity >= 0),
    current_quantity NUMERIC(14, 4) NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (
        status IN ('ACTIVE', 'DEPLETED', 'EXPIRED', 'WRITTEN_OFF')
    ),
    batch_load_id UUID NULL REFERENCES inventory_batch_loads(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inventory_lot_branch_item_code UNIQUE (tenant_id, branch_id, inventory_item_id, lot_code)
);

CREATE INDEX IF NOT EXISTS idx_inventory_lots_fefo
    ON inventory_lots(tenant_id, branch_id, inventory_item_id, expiration_date ASC NULLS LAST, received_date ASC, created_at ASC)
    WHERE current_quantity > 0;

CREATE INDEX IF NOT EXISTS idx_inventory_lots_expiry_alert
    ON inventory_lots(tenant_id, branch_id, expiration_date)
    WHERE current_quantity > 0 AND expiration_date IS NOT NULL;

CREATE TABLE IF NOT EXISTS inventory_count_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    session_code VARCHAR(40) NOT NULL,
    category_id UUID NULL REFERENCES inventory_categories(id) ON DELETE SET NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'APPLIED', 'CANCELLED')),
    notes VARCHAR(500) NULL,
    total_items_counted INT NOT NULL DEFAULT 0,
    total_variance_value NUMERIC(14, 2) NOT NULL DEFAULT 0,
    created_by UUID NULL REFERENCES app_users(id) ON DELETE SET NULL,
    applied_by UUID NULL REFERENCES app_users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    applied_at TIMESTAMPTZ NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inventory_count_session_code UNIQUE (tenant_id, branch_id, session_code)
);

CREATE INDEX IF NOT EXISTS idx_inventory_count_sessions_lookup
    ON inventory_count_sessions(tenant_id, branch_id, created_at DESC);

CREATE TABLE IF NOT EXISTS inventory_count_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES inventory_count_sessions(id) ON DELETE CASCADE,
    inventory_item_id UUID NOT NULL REFERENCES inventory_items(id) ON DELETE RESTRICT,
    lot_id UUID NULL REFERENCES inventory_lots(id) ON DELETE SET NULL,
    system_quantity NUMERIC(14, 4) NOT NULL,
    counted_quantity NUMERIC(14, 4) NOT NULL CHECK (counted_quantity >= 0),
    variance_quantity NUMERIC(14, 4) NOT NULL,
    unit_cost_snapshot NUMERIC(12, 4) NOT NULL DEFAULT 0,
    variance_value NUMERIC(14, 2) NOT NULL DEFAULT 0,
    kardex_movement_id UUID NULL,
    notes VARCHAR(255) NULL
);

CREATE INDEX IF NOT EXISTS idx_inventory_count_lines_session
    ON inventory_count_lines(session_id);

-- 2. Evolucion de inventory_items y siembra de categorias raiz 10, 20, 30
ALTER TABLE inventory_items
    ADD COLUMN IF NOT EXISTS category_id UUID NULL REFERENCES inventory_categories(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS barcode VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS item_nature VARCHAR(30) NOT NULL DEFAULT 'RAW_MATERIAL',
    ADD COLUMN IF NOT EXISTS track_lots BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS track_expiration BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS rotation_policy VARCHAR(10) NOT NULL DEFAULT 'NONE',
    ADD COLUMN IF NOT EXISTS expiry_alert_days INT NULL;

ALTER TABLE inventory_items DROP CONSTRAINT IF EXISTS chk_inventory_items_nature;
ALTER TABLE inventory_items ADD CONSTRAINT chk_inventory_items_nature
    CHECK (item_nature IN ('MERCHANDISE', 'RAW_MATERIAL', 'PACKAGING', 'OPERATIONAL_SUPPLY'));

ALTER TABLE inventory_items DROP CONSTRAINT IF EXISTS chk_inventory_items_rotation_policy;
ALTER TABLE inventory_items ADD CONSTRAINT chk_inventory_items_rotation_policy
    CHECK (rotation_policy IN ('FEFO', 'FIFO', 'NONE'));

ALTER TABLE inventory_items DROP CONSTRAINT IF EXISTS chk_inventory_items_expiry_alert_days;
ALTER TABLE inventory_items ADD CONSTRAINT chk_inventory_items_expiry_alert_days
    CHECK (expiry_alert_days IS NULL OR expiry_alert_days >= 0);

UPDATE inventory_items
SET item_nature = CASE
    WHEN item_type = 'FINISHED_GOOD' THEN 'MERCHANDISE'
    ELSE 'RAW_MATERIAL'
END;

CREATE UNIQUE INDEX IF NOT EXISTS uq_inventory_items_tenant_barcode
    ON inventory_items(tenant_id, UPPER(barcode))
    WHERE barcode IS NOT NULL AND TRIM(barcode) <> '' AND deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_inventory_items_category
    ON inventory_items(tenant_id, category_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_inventory_items_nature
    ON inventory_items(tenant_id, item_nature)
    WHERE deleted_at IS NULL;

INSERT INTO inventory_categories (
    id, tenant_id, parent_id, code, name, materialized_path, depth, sort_order,
    default_item_nature, default_track_lots, default_track_expiration, default_expiry_alert_days,
    is_active, created_at, updated_at, version
)
SELECT
    md5('inv_cat:' || t.id::text || ':10')::uuid,
    t.id,
    NULL,
    '10',
    'Mercaderías y Productos Terminados',
    '/' || md5('inv_cat:' || t.id::text || ':10')::uuid::text || '/',
    0,
    10,
    'MERCHANDISE',
    FALSE,
    FALSE,
    30,
    TRUE,
    NOW(),
    NOW(),
    0
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM inventory_categories c
    WHERE c.tenant_id = t.id AND UPPER(c.code) = '10' AND c.deleted_at IS NULL
)
ON CONFLICT (id) DO NOTHING;

INSERT INTO inventory_categories (
    id, tenant_id, parent_id, code, name, materialized_path, depth, sort_order,
    default_item_nature, default_track_lots, default_track_expiration, default_expiry_alert_days,
    is_active, created_at, updated_at, version
)
SELECT
    md5('inv_cat:' || t.id::text || ':20')::uuid,
    t.id,
    NULL,
    '20',
    'Insumos Directos y Materias Primas',
    '/' || md5('inv_cat:' || t.id::text || ':20')::uuid::text || '/',
    0,
    20,
    'RAW_MATERIAL',
    FALSE,
    FALSE,
    30,
    TRUE,
    NOW(),
    NOW(),
    0
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM inventory_categories c
    WHERE c.tenant_id = t.id AND UPPER(c.code) = '20' AND c.deleted_at IS NULL
)
ON CONFLICT (id) DO NOTHING;

INSERT INTO inventory_categories (
    id, tenant_id, parent_id, code, name, materialized_path, depth, sort_order,
    default_item_nature, default_track_lots, default_track_expiration, default_expiry_alert_days,
    is_active, created_at, updated_at, version
)
SELECT
    md5('inv_cat:' || t.id::text || ':30')::uuid,
    t.id,
    NULL,
    '30',
    'Empaques y Suministros Operativos',
    '/' || md5('inv_cat:' || t.id::text || ':30')::uuid::text || '/',
    0,
    30,
    'OPERATIONAL_SUPPLY',
    FALSE,
    FALSE,
    30,
    TRUE,
    NOW(),
    NOW(),
    0
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM inventory_categories c
    WHERE c.tenant_id = t.id AND UPPER(c.code) = '30' AND c.deleted_at IS NULL
)
ON CONFLICT (id) DO NOTHING;

UPDATE inventory_items ii
SET category_id = (
    SELECT c.id
    FROM inventory_categories c
    WHERE c.tenant_id = ii.tenant_id
      AND UPPER(c.code) = CASE WHEN ii.item_nature = 'MERCHANDISE' THEN '10' ELSE '20' END
      AND c.deleted_at IS NULL
    ORDER BY c.created_at ASC
    LIMIT 1
)
WHERE ii.category_id IS NULL;

-- 3. Evolucion de inventory_batch_loads e inventory_batch_load_items
ALTER TABLE inventory_batch_loads
    ADD COLUMN IF NOT EXISTS client_batch_id UUID NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_inventory_batch_loads_client_id
    ON inventory_batch_loads(tenant_id, client_batch_id)
    WHERE client_batch_id IS NOT NULL;

ALTER TABLE inventory_batch_load_items
    ADD COLUMN IF NOT EXISTS packaging_id UUID NULL REFERENCES inventory_item_packagings(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS packaging_name VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS packaging_factor NUMERIC(14, 4) NOT NULL DEFAULT 1.0000,
    ADD COLUMN IF NOT EXISTS entered_quantity NUMERIC(14, 4) NULL,
    ADD COLUMN IF NOT EXISTS lot_code VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS expiration_date DATE NULL,
    ADD COLUMN IF NOT EXISTS lot_id UUID NULL REFERENCES inventory_lots(id) ON DELETE SET NULL;

-- 4. Unificacion cero-legacy: backfill ingredients restantes, dishes, dish_recipes,
--    modifiers, order_item_modifiers, purchase_items, branch_stock y kardex_movements

-- 4.1 Backfill de ingredients sin inventory_item_id propagando soft-delete (V48)
INSERT INTO inventory_items (
    id, tenant_id, branch_id, category_id, code, name, unit,
    item_type, item_nature, base_unit_cost, current_stock, min_stock,
    track_lots, track_expiration, rotation_policy,
    is_active, deleted_at, deleted_by, created_at, updated_at, version
)
SELECT
    md5('ing_inv_item:' || i.id::text)::uuid,
    i.tenant_id,
    NULL,
    (
        SELECT c.id
        FROM inventory_categories c
        WHERE c.tenant_id = i.tenant_id AND UPPER(c.code) = '20' AND c.deleted_at IS NULL
        ORDER BY c.created_at ASC
        LIMIT 1
    ),
    'ING-' || UPPER(LEFT(REPLACE(i.id::text, '-', ''), 12)),
    LEFT(i.name, 150),
    LEFT(i.unit_of_measure, 30),
    'RAW',
    'RAW_MATERIAL',
    COALESCE((
        SELECT bs.average_unit_cost
        FROM branch_stock bs
        WHERE bs.tenant_id = i.tenant_id AND bs.ingredient_id = i.id
        ORDER BY bs.last_updated DESC
        LIMIT 1
    ), 0),
    COALESCE((
        SELECT SUM(bs.current_quantity)
        FROM branch_stock bs
        WHERE bs.tenant_id = i.tenant_id AND bs.ingredient_id = i.id
    ), 0),
    COALESCE(i.min_stock_alert, 0),
    FALSE,
    FALSE,
    'NONE',
    COALESCE(i.is_active, TRUE),
    i.deleted_at,
    i.deleted_by,
    COALESCE(i.created_at, NOW()),
    NOW(),
    0
FROM ingredients i
WHERE i.inventory_item_id IS NULL
ON CONFLICT (id) DO NOTHING;

UPDATE ingredients
SET inventory_item_id = md5('ing_inv_item:' || id::text)::uuid
WHERE inventory_item_id IS NULL;

-- 4.2 Evolucion de dishes hacia inventory_item_id e inventory_qty_per_sale
ALTER TABLE dishes
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID NULL REFERENCES inventory_items(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS inventory_qty_per_sale NUMERIC(12, 4) NOT NULL DEFAULT 1.0000;

ALTER TABLE dishes DROP CONSTRAINT IF EXISTS chk_dishes_inventory_qty_per_sale;
ALTER TABLE dishes ADD CONSTRAINT chk_dishes_inventory_qty_per_sale
    CHECK (inventory_qty_per_sale > 0);

UPDATE dishes d
SET inventory_item_id = (
    SELECT ii.id
    FROM inventory_items ii
    WHERE ii.tenant_id = d.tenant_id
      AND UPPER(ii.code) = UPPER(d.code)
      AND ii.deleted_at IS NULL
    ORDER BY (CASE WHEN ii.branch_id = d.branch_id THEN 0 WHEN ii.branch_id IS NULL THEN 1 ELSE 2 END), ii.created_at ASC
    LIMIT 1
)
WHERE d.inventory_item_id IS NULL
  AND (
      d.inventory_strategy = 'DISH_AS_INVENTORY_UNIT'
      OR EXISTS (SELECT 1 FROM branch_stock bs WHERE bs.dish_id = d.id)
      OR EXISTS (SELECT 1 FROM kardex_movements km WHERE km.dish_id = d.id)
  )
  AND EXISTS (
      SELECT 1 FROM inventory_items ii
      WHERE ii.tenant_id = d.tenant_id
        AND UPPER(ii.code) = UPPER(d.code)
        AND ii.deleted_at IS NULL
  );

INSERT INTO inventory_items (
    id, tenant_id, branch_id, category_id, code, name, unit,
    item_type, item_nature, base_unit_cost, current_stock, min_stock,
    track_lots, track_expiration, rotation_policy,
    is_active, deleted_at, deleted_by, created_at, updated_at, version
)
SELECT
    md5('dish_inv_item:' || cand.id::text)::uuid,
    cand.tenant_id,
    cand.branch_id,
    (
        SELECT c.id
        FROM inventory_categories c
        WHERE c.tenant_id = cand.tenant_id AND UPPER(c.code) = '10' AND c.deleted_at IS NULL
        ORDER BY c.created_at ASC
        LIMIT 1
    ),
    cand.resolved_code,
    LEFT(cand.name, 150),
    'UND',
    'FINISHED_GOOD',
    'MERCHANDISE',
    COALESCE((
        SELECT bs.average_unit_cost
        FROM branch_stock bs
        WHERE bs.dish_id = cand.id
        ORDER BY bs.last_updated DESC
        LIMIT 1
    ), 0),
    COALESCE((
        SELECT SUM(bs.current_quantity)
        FROM branch_stock bs
        WHERE bs.dish_id = cand.id
    ), 0),
    0,
    FALSE,
    FALSE,
    'NONE',
    COALESCE(cand.is_available, TRUE),
    cand.deleted_at,
    cand.deleted_by,
    COALESCE(cand.created_at, NOW()),
    NOW(),
    0
FROM (
    SELECT
        d.*,
        CASE
            WHEN ROW_NUMBER() OVER (PARTITION BY d.tenant_id, UPPER(d.code) ORDER BY d.created_at, d.id) = 1
                 AND NOT EXISTS (
                     SELECT 1 FROM inventory_items ii
                     WHERE ii.tenant_id = d.tenant_id AND UPPER(ii.code) = UPPER(d.code)
                 )
            THEN LEFT(d.code, 50)
            ELSE LEFT(d.code, 42) || '-' || UPPER(LEFT(REPLACE(d.id::text, '-', ''), 6))
        END AS resolved_code
    FROM dishes d
    WHERE d.inventory_item_id IS NULL
      AND (
          d.inventory_strategy = 'DISH_AS_INVENTORY_UNIT'
          OR EXISTS (SELECT 1 FROM branch_stock bs WHERE bs.dish_id = d.id)
          OR EXISTS (SELECT 1 FROM kardex_movements km WHERE km.dish_id = d.id)
      )
) cand
ON CONFLICT (tenant_id, code) DO NOTHING;

UPDATE dishes d
SET inventory_item_id = md5('dish_inv_item:' || d.id::text)::uuid
WHERE d.inventory_item_id IS NULL
  AND EXISTS (
      SELECT 1 FROM inventory_items ii
      WHERE ii.id = md5('dish_inv_item:' || d.id::text)::uuid
  );

CREATE INDEX IF NOT EXISTS idx_dishes_inventory_item
    ON dishes(tenant_id, inventory_item_id)
    WHERE inventory_item_id IS NOT NULL;

-- 4.3 Migracion directa de dish_recipes hacia inventory_item_id NOT NULL
ALTER TABLE dish_recipes
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID NULL REFERENCES inventory_items(id) ON DELETE RESTRICT;

UPDATE dish_recipes dr
SET inventory_item_id = i.inventory_item_id
FROM ingredients i
WHERE dr.ingredient_id = i.id
  AND dr.inventory_item_id IS NULL;

UPDATE dish_recipes dr
SET quantity = agg.total_qty
FROM (
    SELECT MIN(id::text)::uuid AS keep_id, dish_id, inventory_item_id, SUM(quantity) AS total_qty
    FROM dish_recipes
    WHERE inventory_item_id IS NOT NULL
    GROUP BY dish_id, inventory_item_id
    HAVING COUNT(*) > 1
) agg
WHERE dr.id = agg.keep_id;

DELETE FROM dish_recipes dr
USING (
    SELECT MIN(id::text)::uuid AS keep_id, dish_id, inventory_item_id
    FROM dish_recipes
    WHERE inventory_item_id IS NOT NULL
    GROUP BY dish_id, inventory_item_id
    HAVING COUNT(*) > 1
) dup
WHERE dr.dish_id = dup.dish_id
  AND dr.inventory_item_id = dup.inventory_item_id
  AND dr.id <> dup.keep_id;

ALTER TABLE dish_recipes ALTER COLUMN inventory_item_id SET NOT NULL;
ALTER TABLE dish_recipes DROP CONSTRAINT IF EXISTS uq_dish_ingredient;
ALTER TABLE dish_recipes DROP COLUMN IF EXISTS ingredient_id;
ALTER TABLE dish_recipes DROP CONSTRAINT IF EXISTS uq_dish_recipe_item;
ALTER TABLE dish_recipes ADD CONSTRAINT uq_dish_recipe_item UNIQUE (dish_id, inventory_item_id);

-- 4.4 Migracion de modifiers, order_item_modifiers y purchase_items
ALTER TABLE modifiers
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID NULL REFERENCES inventory_items(id) ON DELETE SET NULL;

UPDATE modifiers m
SET inventory_item_id = i.inventory_item_id
FROM ingredients i
WHERE m.ingredient_id = i.id
  AND m.inventory_item_id IS NULL;

ALTER TABLE modifiers DROP COLUMN IF EXISTS ingredient_id;

ALTER TABLE order_item_modifiers
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID NULL;

UPDATE order_item_modifiers oim
SET inventory_item_id = i.inventory_item_id
FROM ingredients i
WHERE oim.ingredient_id = i.id
  AND oim.inventory_item_id IS NULL;

ALTER TABLE order_item_modifiers DROP COLUMN IF EXISTS ingredient_id;

ALTER TABLE purchase_items
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID NULL REFERENCES inventory_items(id) ON DELETE SET NULL;

UPDATE purchase_items pi
SET inventory_item_id = i.inventory_item_id
FROM ingredients i
WHERE pi.ingredient_id = i.id
  AND pi.inventory_item_id IS NULL;

ALTER TABLE purchase_items DROP COLUMN IF EXISTS ingredient_id;

-- 4.5 Unificacion 100% inventory_item_id NOT NULL en branch_stock
UPDATE branch_stock bs
SET inventory_item_id = i.inventory_item_id
FROM ingredients i
WHERE bs.ingredient_id = i.id
  AND bs.inventory_item_id IS NULL;

UPDATE branch_stock bs
SET inventory_item_id = d.inventory_item_id
FROM dishes d
WHERE bs.dish_id = d.id
  AND bs.inventory_item_id IS NULL;

UPDATE branch_stock bs
SET current_quantity = agg.total_qty,
    average_unit_cost = agg.weighted_cost
FROM (
    SELECT MIN(id::text)::uuid AS keep_id,
           tenant_id,
           branch_id,
           inventory_item_id,
           SUM(current_quantity) AS total_qty,
           CASE
               WHEN SUM(GREATEST(current_quantity, 0)) > 0
               THEN ROUND(
                   SUM(GREATEST(current_quantity, 0) * average_unit_cost)
                   / SUM(GREATEST(current_quantity, 0)),
                   4
               )
               ELSE MAX(average_unit_cost)
           END AS weighted_cost
    FROM branch_stock
    WHERE inventory_item_id IS NOT NULL
    GROUP BY tenant_id, branch_id, inventory_item_id
    HAVING COUNT(*) > 1
) agg
WHERE bs.id = agg.keep_id;

DELETE FROM branch_stock bs
USING (
    SELECT MIN(id::text)::uuid AS keep_id, tenant_id, branch_id, inventory_item_id
    FROM branch_stock
    WHERE inventory_item_id IS NOT NULL
    GROUP BY tenant_id, branch_id, inventory_item_id
    HAVING COUNT(*) > 1
) dup
WHERE bs.tenant_id = dup.tenant_id
  AND bs.branch_id = dup.branch_id
  AND bs.inventory_item_id = dup.inventory_item_id
  AND bs.id <> dup.keep_id;

ALTER TABLE branch_stock DROP CONSTRAINT IF EXISTS chk_branch_stock_target;
ALTER TABLE branch_stock DROP CONSTRAINT IF EXISTS uq_branch_ingredient;
DROP INDEX IF EXISTS uq_branch_stock_inventory_item;
DROP INDEX IF EXISTS idx_branch_stock_dish;
DROP INDEX IF EXISTS idx_branch_stock_inventory_item;
ALTER TABLE branch_stock DROP CONSTRAINT IF EXISTS branch_stock_inventory_item_id_fkey;

ALTER TABLE branch_stock DROP COLUMN IF EXISTS ingredient_id;
ALTER TABLE branch_stock DROP COLUMN IF EXISTS dish_id;

ALTER TABLE branch_stock ALTER COLUMN inventory_item_id SET NOT NULL;
ALTER TABLE branch_stock DROP CONSTRAINT IF EXISTS fk_branch_stock_inventory_item;
ALTER TABLE branch_stock ADD CONSTRAINT fk_branch_stock_inventory_item
    FOREIGN KEY (inventory_item_id) REFERENCES inventory_items(id) ON DELETE RESTRICT;

CREATE UNIQUE INDEX IF NOT EXISTS uq_branch_stock_tenant_branch_item
    ON branch_stock(tenant_id, branch_id, inventory_item_id);

-- 4.6 Unificacion 100% inventory_item_id NOT NULL en kardex_movements + trazabilidad de lotes y motivos
ALTER TABLE kardex_movements
    ADD COLUMN IF NOT EXISTS lot_id UUID NULL REFERENCES inventory_lots(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS movement_reason VARCHAR(40) NULL,
    ADD COLUMN IF NOT EXISTS notes VARCHAR(500) NULL;

UPDATE kardex_movements km
SET inventory_item_id = i.inventory_item_id
FROM ingredients i
WHERE km.ingredient_id = i.id
  AND km.inventory_item_id IS NULL;

UPDATE kardex_movements km
SET inventory_item_id = d.inventory_item_id
FROM dishes d
WHERE km.dish_id = d.id
  AND km.inventory_item_id IS NULL;

ALTER TABLE kardex_movements DROP CONSTRAINT IF EXISTS chk_kardex_target;
ALTER TABLE kardex_movements DROP CONSTRAINT IF EXISTS kardex_movements_movement_type_check;
DROP INDEX IF EXISTS idx_kardex_lookup;
DROP INDEX IF EXISTS idx_kardex_movements_dish;
DROP INDEX IF EXISTS idx_kardex_movements_inventory_item;
ALTER TABLE kardex_movements DROP CONSTRAINT IF EXISTS kardex_movements_inventory_item_id_fkey;

ALTER TABLE kardex_movements DROP COLUMN IF EXISTS ingredient_id;
ALTER TABLE kardex_movements DROP COLUMN IF EXISTS dish_id;

ALTER TABLE kardex_movements ALTER COLUMN inventory_item_id SET NOT NULL;
ALTER TABLE kardex_movements DROP CONSTRAINT IF EXISTS fk_kardex_inventory_item;
ALTER TABLE kardex_movements ADD CONSTRAINT fk_kardex_inventory_item
    FOREIGN KEY (inventory_item_id) REFERENCES inventory_items(id) ON DELETE RESTRICT;

ALTER TABLE kardex_movements ADD CONSTRAINT kardex_movements_movement_type_check CHECK (
    movement_type IN (
        'PURCHASE_IN',
        'SALE_OUT',
        'SALE_CONSUMPTION',
        'WASTE_ADJUSTMENT',
        'WASTE_OUT',
        'RETURN_IN',
        'TRANSFER_IN',
        'TRANSFER_OUT',
        'INITIAL_INVENTORY',
        'INITIAL_STOCK',
        'PHYSICAL_COUNT_ADJUSTMENT',
        'CANCELLATION_REVERSAL',
        'OPERATIONAL_CONSUMPTION',
        'EXPIRED_WRITE_OFF',
        'WASTE_DAMAGE',
        'INTERNAL_CAPITALIZATION',
        'FOUND_SURPLUS',
        'SUPPLIER_BONUS'
    )
);

ALTER TABLE kardex_movements DROP CONSTRAINT IF EXISTS kardex_movements_reason_check;
ALTER TABLE kardex_movements ADD CONSTRAINT kardex_movements_reason_check CHECK (
    movement_reason IS NULL OR movement_reason IN (
        'OPERATIONAL_CONSUMPTION',
        'EXPIRED_WRITE_OFF',
        'WASTE_DAMAGE',
        'INTERNAL_CAPITALIZATION',
        'FOUND_SURPLUS',
        'SUPPLIER_BONUS'
    )
);

CREATE INDEX IF NOT EXISTS idx_kardex_tenant_branch_item_date
    ON kardex_movements(tenant_id, branch_id, inventory_item_id, movement_date DESC);

CREATE INDEX IF NOT EXISTS idx_kardex_lot
    ON kardex_movements(lot_id)
    WHERE lot_id IS NOT NULL;

-- 4.7 Eliminacion definitiva de la tabla legacy ingredients
DROP TABLE IF EXISTS ingredients;

-- 5. Limpieza de catalog-ingredients conservando CATALOG_RECIPES y retiro de parametro legacy
UPDATE system_programs
SET query_params_json = '{"tab":"dishes"}',
    default_label = 'Recetas y Composición (BOM)',
    default_short_label = 'Recetas BOM',
    test_id = 'nav-catalog-recipes'
WHERE code = 'CATALOG_RECIPES';

UPDATE vertical_profiles
SET menu_sections_json = (
    SELECT COALESCE(
        jsonb_agg(
            CASE
                WHEN sec ? 'children' AND jsonb_typeof(sec->'children') = 'array' THEN
                    jsonb_set(
                        sec,
                        '{children}',
                        COALESCE(
                            (
                                SELECT jsonb_agg(ch)
                                FROM jsonb_array_elements(sec->'children') AS ch
                                WHERE ch->>'id' IS DISTINCT FROM 'catalog-ingredients'
                            ),
                            '[]'::jsonb
                        )
                    )
                ELSE sec
            END
        ),
        '[]'::jsonb
    )::text
    FROM jsonb_array_elements(menu_sections_json::jsonb) AS sec
),
updated_at = NOW()
WHERE menu_sections_json LIKE '%catalog-ingredients%';

UPDATE tenant_menu_overrides
SET menu_sections = (
    SELECT COALESCE(
        jsonb_agg(
            CASE
                WHEN sec ? 'children' AND jsonb_typeof(sec->'children') = 'array' THEN
                    jsonb_set(
                        sec,
                        '{children}',
                        COALESCE(
                            (
                                SELECT jsonb_agg(ch)
                                FROM jsonb_array_elements(sec->'children') AS ch
                                WHERE ch->>'id' IS DISTINCT FROM 'catalog-ingredients'
                            ),
                            '[]'::jsonb
                        )
                    )
                ELSE sec
            END
        ),
        '[]'::jsonb
    )
    FROM jsonb_array_elements(menu_sections) AS sec
),
updated_at = NOW()
WHERE menu_sections::text LIKE '%catalog-ingredients%';

DELETE FROM branch_settings
WHERE setting_key = 'inventory.auto_sync_from_catalog';

DELETE FROM tenant_settings
WHERE setting_key = 'inventory.auto_sync_from_catalog';
