-- ============================================================================
-- V34__tenant_audit_logs_partitioned.sql
-- Tabla particionada declarativamente por rango mensual (created_at) para
-- auditoría de seguridad y mutaciones críticas multi-tenant (TASK-905 / PB-089).
-- ============================================================================

CREATE TABLE IF NOT EXISTS tenant_audit_logs (
    id UUID NOT NULL,
    tenant_id UUID,
    branch_id UUID,
    actor_user_id UUID,
    actor_username VARCHAR(120),
    action VARCHAR(80) NOT NULL,
    category VARCHAR(40) NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    target_type VARCHAR(60),
    target_id VARCHAR(120),
    details_json TEXT,
    ip_address VARCHAR(45),
    user_agent VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

CREATE INDEX IF NOT EXISTS idx_tenant_audit_logs_tenant_created
    ON tenant_audit_logs (tenant_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_tenant_audit_logs_tenant_action
    ON tenant_audit_logs (tenant_id, action, created_at DESC);

CREATE OR REPLACE FUNCTION ensure_tenant_audit_log_partition(target_month DATE)
RETURNS VOID AS $$
DECLARE
    month_start TIMESTAMPTZ := date_trunc('month', target_month)::timestamptz;
    month_end TIMESTAMPTZ := (date_trunc('month', target_month) + INTERVAL '1 month')::timestamptz;
    part_name TEXT := 'tenant_audit_logs_y' || to_char(month_start, 'YYYY') || 'm' || to_char(month_start, 'MM');
BEGIN
    EXECUTE format(
        'CREATE TABLE IF NOT EXISTS %I PARTITION OF tenant_audit_logs FOR VALUES FROM (%L) TO (%L)',
        part_name,
        month_start,
        month_end
    );
END;
$$ LANGUAGE plpgsql;

DO $$
DECLARE
    i INT;
BEGIN
    FOR i IN 0..3 LOOP
        PERFORM ensure_tenant_audit_log_partition((date_trunc('month', CURRENT_DATE) + (i || ' months')::interval)::date);
    END LOOP;
END $$;

CREATE TABLE IF NOT EXISTS tenant_audit_logs_default
    PARTITION OF tenant_audit_logs DEFAULT;
