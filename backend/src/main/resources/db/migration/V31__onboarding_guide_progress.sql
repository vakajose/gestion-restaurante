-- Sprint 8 (TASK-804): Progreso persistente de la Guía Inicial interactiva por usuario y empresa
CREATE TABLE IF NOT EXISTS user_onboarding_progress (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    completed_steps_json TEXT NOT NULL DEFAULT '[]',
    dismissed BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_user_onboarding_progress_tenant_user UNIQUE (tenant_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_user_onboarding_progress_lookup
    ON user_onboarding_progress (tenant_id, user_id);
