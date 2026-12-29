-- ============================================================================
-- V52__wave3_security_and_reporting_soft_delete.sql
-- TASK-1046 (PB-105 / ADR-0039 Oleada 3): Soft delete en app_users, roles y
-- report_templates con índices únicos parciales WHERE deleted_at IS NULL.
-- Nota ADR-0039: branches es disable-only (is_active) y NO incorpora deleted_at.
-- ============================================================================

-- 1. app_users: soft delete + índices únicos parciales por username y email activos
ALTER TABLE app_users
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

ALTER TABLE app_users
    DROP CONSTRAINT IF EXISTS uq_user_tenant_username;

CREATE UNIQUE INDEX IF NOT EXISTS uq_user_tenant_username_active
    ON app_users (tenant_id, username)
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_user_tenant_email_active
    ON app_users (tenant_id, LOWER(email))
    WHERE deleted_at IS NULL AND email IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_app_users_tenant_deleted
    ON app_users (tenant_id)
    WHERE deleted_at IS NULL;

-- 2. roles: soft delete + índice único parcial por código activo
ALTER TABLE roles
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

ALTER TABLE roles
    DROP CONSTRAINT IF EXISTS uq_role_tenant_code;

CREATE UNIQUE INDEX IF NOT EXISTS uq_role_tenant_code_active
    ON roles (tenant_id, code)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_roles_tenant_deleted
    ON roles (tenant_id)
    WHERE deleted_at IS NULL;

-- 3. report_templates: soft delete + índice único parcial por código activo
ALTER TABLE report_templates
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS deleted_by UUID NULL;

ALTER TABLE report_templates
    DROP CONSTRAINT IF EXISTS uq_report_template_code;

CREATE UNIQUE INDEX IF NOT EXISTS uq_report_template_code_active
    ON report_templates (tenant_id, code) NULLS NOT DISTINCT
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_report_templates_tenant_deleted
    ON report_templates (tenant_id)
    WHERE deleted_at IS NULL;
