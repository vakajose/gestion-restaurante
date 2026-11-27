-- ============================================================================
-- V35__agnostic_pos_item_type_and_order_customer.sql
-- TASK-907 (ADR-0038): Generalización agnóstica del Catálogo y POS:
-- 1. Clasificación binaria PHYSICAL_PRODUCT | SERVICE en dishes.
-- 2. Referencia lógica opcional customer_id en orders (sin FK cruzada ni
--    columnas de suscripciones en order_items).
-- ============================================================================

ALTER TABLE dishes
    ADD COLUMN IF NOT EXISTS item_type VARCHAR(20) NOT NULL DEFAULT 'PHYSICAL_PRODUCT';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_dishes_item_type'
          AND conrelid = 'dishes'::regclass
    ) THEN
        ALTER TABLE dishes
            ADD CONSTRAINT chk_dishes_item_type
            CHECK (item_type IN ('PHYSICAL_PRODUCT', 'SERVICE'));
    END IF;
END $$;

ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS customer_id UUID NULL;

CREATE INDEX IF NOT EXISTS idx_orders_tenant_customer
    ON orders (tenant_id, customer_id)
    WHERE customer_id IS NOT NULL;
