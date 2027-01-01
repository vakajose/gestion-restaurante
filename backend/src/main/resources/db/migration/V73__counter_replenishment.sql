-- TASK-1128 etapa 5: reposición del mostrador al abrir la jornada.

CREATE TABLE replenishment_items (
    id                UUID PRIMARY KEY,
    tenant_id         UUID          NOT NULL,
    branch_id         UUID          NOT NULL,
    warehouse_id      UUID          NOT NULL REFERENCES inventory_warehouses (id) ON DELETE CASCADE,
    inventory_item_id UUID          NOT NULL REFERENCES inventory_items (id) ON DELETE CASCADE,
    target_quantity   NUMERIC(12,4) NOT NULL CHECK (target_quantity > 0),
    CONSTRAINT uq_replenishment_items UNIQUE (warehouse_id, inventory_item_id)
);

CREATE INDEX idx_replenishment_items_counter ON replenishment_items (tenant_id, warehouse_id);

CREATE TABLE counter_replenishments (
    service_session_id UUID PRIMARY KEY,
    tenant_id          UUID          NOT NULL,
    branch_id          UUID          NOT NULL,
    status             VARCHAR(10)   NOT NULL CHECK (status IN ('DONE', 'SKIPPED')),
    decided_by         UUID          NOT NULL,
    decided_at         TIMESTAMPTZ   NOT NULL,
    products           INTEGER       NOT NULL,
    units              NUMERIC(12,4) NOT NULL
);

ALTER TABLE kardex_movements ADD COLUMN IF NOT EXISTS is_automatic BOOLEAN NOT NULL DEFAULT FALSE;
