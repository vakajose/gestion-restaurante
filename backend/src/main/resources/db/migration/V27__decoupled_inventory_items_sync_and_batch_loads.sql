-- ============================================================================
-- V27__decoupled_inventory_items_sync_and_batch_loads.sql
-- Inventario Agnostico Desacoplado, Puente Insumo->Inventario y Carga en Lote
-- Requerimientos: PB-070 (TASK-713) y PB-071 (TASK-712)
-- ============================================================================

-- 1. Maestro agnostico de items de inventario
CREATE TABLE IF NOT EXISTS inventory_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    unit VARCHAR(30) NOT NULL,
    item_type VARCHAR(25) NOT NULL DEFAULT 'RAW' CHECK (item_type IN ('RAW', 'PRE_ELABORATED', 'FINISHED_GOOD')),
    base_unit_cost NUMERIC(12, 4) NOT NULL DEFAULT 0,
    current_stock NUMERIC(14, 4) NOT NULL DEFAULT 0,
    min_stock NUMERIC(14, 4) NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inventory_item_code UNIQUE (tenant_id, code)
);

-- 2. Vinculo opcional unidireccional Insumo -> Item de Inventario
ALTER TABLE ingredients
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID NULL;

-- 3. Soporte de inventory_item_id en branch_stock y kardex_movements
ALTER TABLE branch_stock
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID REFERENCES inventory_items(id) ON DELETE SET NULL;

ALTER TABLE kardex_movements
    ADD COLUMN IF NOT EXISTS inventory_item_id UUID REFERENCES inventory_items(id) ON DELETE SET NULL;

-- Actualizar CHECK constraints de forma idempotente aceptando inventory_item_id IS NOT NULL
DO $$
BEGIN
    ALTER TABLE branch_stock DROP CONSTRAINT IF EXISTS chk_branch_stock_target;
    ALTER TABLE branch_stock
        ADD CONSTRAINT chk_branch_stock_target CHECK (
            (dish_id IS NOT NULL AND ingredient_id IS NULL AND inventory_item_id IS NULL) OR
            (dish_id IS NULL AND (ingredient_id IS NOT NULL OR inventory_item_id IS NOT NULL))
        );

    ALTER TABLE kardex_movements DROP CONSTRAINT IF EXISTS chk_kardex_target;
    ALTER TABLE kardex_movements
        ADD CONSTRAINT chk_kardex_target CHECK (
            (dish_id IS NOT NULL AND ingredient_id IS NULL AND inventory_item_id IS NULL) OR
            (dish_id IS NULL AND (ingredient_id IS NOT NULL OR inventory_item_id IS NOT NULL))
        );
END $$;

-- 4. Backfill idempotente de ingredientes existentes hacia inventory_items
DO $$
DECLARE
    ing_rec RECORD;
    v_item_id UUID;
    v_seq INT;
    v_code VARCHAR(50);
    v_base_cost NUMERIC(12, 4);
    v_stock NUMERIC(14, 4);
BEGIN
    FOR ing_rec IN
        SELECT id, tenant_id, name, unit_of_measure, min_stock_alert, created_at
        FROM ingredients
        WHERE inventory_item_id IS NULL
        ORDER BY tenant_id, created_at, id
    LOOP
        v_seq := 1;
        LOOP
            v_code := 'ING-' || LPAD(v_seq::TEXT, 4, '0');
            EXIT WHEN NOT EXISTS (
                SELECT 1
                FROM inventory_items
                WHERE tenant_id = ing_rec.tenant_id
                  AND code = v_code
            );
            v_seq := v_seq + 1;
        END LOOP;

        SELECT COALESCE((
            SELECT bs.average_unit_cost
            FROM branch_stock bs
            WHERE bs.tenant_id = ing_rec.tenant_id
              AND bs.ingredient_id = ing_rec.id
            ORDER BY bs.last_updated DESC
            LIMIT 1
        ), 0) INTO v_base_cost;

        SELECT COALESCE((
            SELECT SUM(bs.current_quantity)
            FROM branch_stock bs
            WHERE bs.tenant_id = ing_rec.tenant_id
              AND bs.ingredient_id = ing_rec.id
        ), 0) INTO v_stock;

        v_item_id := gen_random_uuid();

        INSERT INTO inventory_items (
            id,
            tenant_id,
            branch_id,
            code,
            name,
            unit,
            item_type,
            base_unit_cost,
            current_stock,
            min_stock,
            is_active,
            created_at,
            updated_at,
            version
        )
        VALUES (
            v_item_id,
            ing_rec.tenant_id,
            NULL,
            v_code,
            LEFT(ing_rec.name, 150),
            LEFT(ing_rec.unit_of_measure, 30),
            'RAW',
            v_base_cost,
            v_stock,
            COALESCE(ing_rec.min_stock_alert, 0),
            TRUE,
            COALESCE(ing_rec.created_at, CURRENT_TIMESTAMP),
            CURRENT_TIMESTAMP,
            0
        );

        UPDATE ingredients
        SET inventory_item_id = v_item_id
        WHERE id = ing_rec.id;

        UPDATE branch_stock
        SET inventory_item_id = v_item_id
        WHERE tenant_id = ing_rec.tenant_id
          AND ingredient_id = ing_rec.id
          AND inventory_item_id IS NULL;

        UPDATE kardex_movements
        SET inventory_item_id = v_item_id
        WHERE tenant_id = ing_rec.tenant_id
          AND ingredient_id = ing_rec.id
          AND inventory_item_id IS NULL;
    END LOOP;
END $$;

-- 5. Tablas para Carga Multiple en Lote y Bitacora
CREATE TABLE IF NOT EXISTS inventory_batch_loads (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    document_type VARCHAR(30) NOT NULL,
    document_number VARCHAR(80),
    supplier_name VARCHAR(150),
    notes TEXT,
    total_amount NUMERIC(14, 2) NOT NULL DEFAULT 0,
    item_count INT NOT NULL DEFAULT 0,
    loaded_by UUID REFERENCES app_users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS inventory_batch_load_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    batch_load_id UUID NOT NULL REFERENCES inventory_batch_loads(id) ON DELETE CASCADE,
    inventory_item_id UUID NOT NULL REFERENCES inventory_items(id) ON DELETE RESTRICT,
    item_code VARCHAR(50) NOT NULL,
    item_name VARCHAR(150) NOT NULL,
    quantity NUMERIC(14, 4) NOT NULL CHECK (quantity > 0),
    total_cost NUMERIC(14, 2) NOT NULL CHECK (total_cost >= 0),
    unit_cost NUMERIC(12, 4) NOT NULL CHECK (unit_cost >= 0),
    kardex_movement_id UUID
);

-- 6. Indices de busqueda rapida e historial
CREATE INDEX IF NOT EXISTS idx_inventory_items_search
    ON inventory_items(tenant_id, branch_id, code);

CREATE INDEX IF NOT EXISTS idx_inventory_items_tenant_type
    ON inventory_items(tenant_id, item_type, is_active);

CREATE INDEX IF NOT EXISTS idx_ingredients_inventory_item
    ON ingredients(inventory_item_id)
    WHERE inventory_item_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_branch_stock_inventory_item
    ON branch_stock(branch_id, inventory_item_id)
    WHERE inventory_item_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_branch_stock_inventory_item
    ON branch_stock(branch_id, inventory_item_id)
    WHERE inventory_item_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_kardex_movements_inventory_item
    ON kardex_movements(tenant_id, branch_id, inventory_item_id, movement_date DESC)
    WHERE inventory_item_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_inventory_batch_loads_history
    ON inventory_batch_loads(tenant_id, branch_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_inventory_batch_load_items_batch
    ON inventory_batch_load_items(batch_load_id);

CREATE INDEX IF NOT EXISTS idx_inventory_batch_load_items_item
    ON inventory_batch_load_items(inventory_item_id);
