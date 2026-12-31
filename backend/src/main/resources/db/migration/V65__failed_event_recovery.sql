-- TASK-1138 / ADR-0046: reintento de procesos fallidos y constancia de stock por venta.

-- 1. Procesos que fallaron después de una venta o un alta de socio
CREATE TABLE IF NOT EXISTS failed_processes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    process VARCHAR(80) NOT NULL,
    reference_id UUID NOT NULL,
    label VARCHAR(200),
    detail VARCHAR(500),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    policy VARCHAR(40),
    status VARCHAR(20) NOT NULL CHECK (status IN ('RETRYING', 'NEEDS_ATTENTION', 'RESOLVED')),
    retries INT NOT NULL DEFAULT 0,
    failed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    attempt_started_at TIMESTAMP WITH TIME ZONE,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    last_error VARCHAR(500),
    resolved_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_failed_process_reference UNIQUE (tenant_id, reference_id, process)
);

COMMENT ON COLUMN failed_processes.policy IS
    'Regla vigente cuando falló por primera vez; cambiar el parámetro después no la modifica';

CREATE INDEX IF NOT EXISTS idx_failed_processes_due
    ON failed_processes (next_attempt_at) WHERE status = 'RETRYING';
CREATE INDEX IF NOT EXISTS idx_failed_processes_unresolved
    ON failed_processes (tenant_id, branch_id, occurred_at DESC) WHERE status <> 'RESOLVED';

-- 2. Constancia de que una venta, o su anulación, ya se procesó en el stock
CREATE TABLE IF NOT EXISTS order_stock_applications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    order_id UUID NOT NULL,
    ticket_number VARCHAR(50),
    operation VARCHAR(20) NOT NULL CHECK (operation IN ('DEDUCTION', 'CANCELLATION')),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    applied_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_order_stock_operation UNIQUE (tenant_id, order_id, operation)
);

CREATE INDEX IF NOT EXISTS idx_order_stock_applied
    ON order_stock_applications (tenant_id, branch_id, applied_at);

CREATE TABLE IF NOT EXISTS order_stock_application_lines (
    application_id UUID NOT NULL REFERENCES order_stock_applications(id) ON DELETE CASCADE,
    inventory_item_id UUID NOT NULL REFERENCES inventory_items(id) ON DELETE CASCADE,
    quantity NUMERIC(12, 4) NOT NULL,
    outcome VARCHAR(30) NOT NULL CHECK (outcome IN ('APPLIED', 'COVERED_BY_COUNT', 'CANCELLED_BEFORE_APPLY')),
    counted_at TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (application_id, inventory_item_id)
);

CREATE INDEX IF NOT EXISTS idx_order_stock_lines_covered
    ON order_stock_application_lines (application_id) WHERE outcome = 'COVERED_BY_COUNT';

-- 3. Búsquedas del reintento y de ventas anteriores a la constancia
CREATE INDEX IF NOT EXISTS idx_event_publication_pending
    ON event_publication (listener_id) WHERE completion_date IS NULL;
CREATE INDEX IF NOT EXISTS idx_kardex_reference
    ON kardex_movements (reference_id) WHERE reference_id IS NOT NULL;
