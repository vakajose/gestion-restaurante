-- ============================================================================
-- V37__subscriptions_access_credentials_and_attendance.sql
-- TASK-909 & TASK-910 (ADR-0038): Motor cohesivo de planes de membresía,
-- activadores N:M, suscripciones de clientes (@Version), congelamientos,
-- credenciales 1:N y bitácora de asistencias. Cero FKs hacia módulos externos.
-- Nota: usa membership_plans para no colisionar con subscription_plans (backoffice SaaS).
-- ============================================================================

CREATE TABLE IF NOT EXISTS membership_plans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT NULL,
    plan_mode VARCHAR(20) NOT NULL,
    duration_days INT NULL,
    total_sessions INT NULL,
    branch_scope VARCHAR(25) NOT NULL DEFAULT 'SINGLE_BRANCH',
    default_branch_id UUID NULL,
    allowed_days_mask VARCHAR(30) NOT NULL DEFAULT 'MON,TUE,WED,THU,FRI,SAT,SUN',
    allowed_time_from TIME NULL,
    allowed_time_to TIME NULL,
    max_checkins_per_day INT NULL,
    allow_freeze BOOLEAN NOT NULL DEFAULT FALSE,
    max_freeze_days INT NOT NULL DEFAULT 0,
    selection_priority INT NOT NULL DEFAULT 100,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_membership_plans_mode
        CHECK (plan_mode IN ('DURATION', 'SESSION_PACK')),
    CONSTRAINT chk_membership_plans_branch_scope
        CHECK (branch_scope IN ('SINGLE_BRANCH', 'ALL_BRANCHES', 'SELECTED_BRANCHES'))
);

CREATE INDEX IF NOT EXISTS idx_membership_plans_tenant_active
    ON membership_plans (tenant_id, is_active, selection_priority);

CREATE TABLE IF NOT EXISTS membership_plan_branches (
    plan_id UUID NOT NULL REFERENCES membership_plans(id) ON DELETE CASCADE,
    tenant_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    PRIMARY KEY (plan_id, branch_id)
);

CREATE TABLE IF NOT EXISTS membership_plan_triggers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    plan_id UUID NOT NULL REFERENCES membership_plans(id) ON DELETE CASCADE,
    trigger_source VARCHAR(30) NOT NULL,
    catalog_item_id UUID NULL,
    catalog_item_kind VARCHAR(20) NULL,
    quantity_multiplier INT NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_membership_trigger_source
        CHECK (trigger_source IN ('CATALOG_ITEM', 'CUSTOMER_ONBOARDING')),
    CONSTRAINT chk_membership_trigger_catalog_kind
        CHECK (catalog_item_kind IS NULL OR catalog_item_kind IN ('DISH', 'COMBO'))
);

CREATE INDEX IF NOT EXISTS idx_membership_plan_triggers_lookup
    ON membership_plan_triggers (tenant_id, trigger_source, catalog_item_id, is_active);

CREATE TABLE IF NOT EXISTS customer_subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    plan_id UUID NOT NULL REFERENCES membership_plans(id),
    source_order_id UUID NULL,
    source_order_item_id UUID NULL,
    status VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    initial_sessions INT NULL,
    remaining_sessions INT NULL,
    used_count INT NOT NULL DEFAULT 0,
    cancelled_reason VARCHAR(200) NULL,
    cancelled_by UUID NULL,
    cancelled_authorized_by UUID NULL,
    cancelled_at TIMESTAMPTZ NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_customer_subscriptions_status
        CHECK (status IN ('SCHEDULED', 'ACTIVE', 'FROZEN', 'EXPIRED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_customer_subscriptions_lookup
    ON customer_subscriptions (tenant_id, customer_id, status, end_date);

CREATE INDEX IF NOT EXISTS idx_customer_subscriptions_source_order
    ON customer_subscriptions (tenant_id, source_order_id, source_order_item_id);

CREATE TABLE IF NOT EXISTS subscription_freezes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    subscription_id UUID NOT NULL REFERENCES customer_subscriptions(id) ON DELETE CASCADE,
    freeze_start_date DATE NOT NULL,
    freeze_end_date DATE NOT NULL,
    days_extended INT NOT NULL,
    reason TEXT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_subscription_freezes_sub
    ON subscription_freezes (tenant_id, subscription_id, freeze_end_date);

CREATE TABLE IF NOT EXISTS access_credentials (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    credential_type VARCHAR(25) NOT NULL,
    credential_value VARCHAR(128) NOT NULL,
    label VARCHAR(60) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    revoked_at TIMESTAMPTZ NULL,
    CONSTRAINT chk_access_credentials_type
        CHECK (credential_type IN ('QR_DIGITAL', 'RFID_CARD', 'BIOMETRIC_HASH'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_access_credentials_active_value
    ON access_credentials (tenant_id, credential_value)
    WHERE is_active = TRUE;

CREATE INDEX IF NOT EXISTS idx_access_credentials_customer
    ON access_credentials (tenant_id, customer_id, is_active);

CREATE TABLE IF NOT EXISTS attendance_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    customer_id UUID NULL,
    subscription_id UUID NULL REFERENCES customer_subscriptions(id),
    credential_type VARCHAR(25) NOT NULL,
    credential_value_masked VARCHAR(64) NULL,
    decision VARCHAR(25) NOT NULL,
    denial_reason VARCHAR(40) NULL,
    client_event_id UUID NULL UNIQUE,
    checked_in_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    registered_by UUID NULL,
    CONSTRAINT chk_attendance_logs_credential_type
        CHECK (credential_type IN ('CI', 'QR_CAMERA', 'MANUAL', 'OFFLINE_SYNC')),
    CONSTRAINT chk_attendance_logs_decision
        CHECK (decision IN ('GRANTED', 'GRANTED_GRACE', 'DENIED', 'OFFLINE_OPTIMISTIC'))
);

CREATE INDEX IF NOT EXISTS idx_attendance_logs_branch_time
    ON attendance_logs (tenant_id, branch_id, checked_in_at DESC);
