-- ============================================================================
-- V57__transactional_mail_engine_and_housekeeping.sql
-- Motor agnóstico, asíncrono y orientado a eventos de correo transaccional
-- administrado desde Backoffice + parámetros de retención Housekeeping (ADR-0042).
-- ============================================================================

CREATE TABLE IF NOT EXISTS mail_provider_config (
    id SMALLINT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    provider VARCHAR(20) NOT NULL DEFAULT 'NOOP' CHECK (provider IN ('NOOP', 'SMTP')),
    from_address VARCHAR(255) NOT NULL DEFAULT 'no-reply@tecton.work',
    from_name VARCHAR(120) NOT NULL DEFAULT 'Tecton',
    reply_to VARCHAR(255),
    smtp_host VARCHAR(255),
    smtp_port INTEGER NOT NULL DEFAULT 587 CHECK (smtp_port BETWEEN 1 AND 65535),
    smtp_username VARCHAR(255),
    smtp_password_encrypted TEXT,
    smtp_auth BOOLEAN NOT NULL DEFAULT TRUE,
    smtp_starttls BOOLEAN NOT NULL DEFAULT TRUE,
    sandbox_override_recipient VARCHAR(255),
    daily_quota_limit INTEGER NOT NULL DEFAULT 300 CHECK (daily_quota_limit BETWEEN 1 AND 1000000),
    retry_max_attempts INTEGER NOT NULL DEFAULT 4 CHECK (retry_max_attempts BETWEEN 1 AND 10),
    retry_initial_delay_seconds INTEGER NOT NULL DEFAULT 60 CHECK (retry_initial_delay_seconds BETWEEN 15 AND 3600),
    retry_backoff_multiplier INTEGER NOT NULL DEFAULT 3 CHECK (retry_backoff_multiplier BETWEEN 1 AND 5),
    retry_max_delay_seconds INTEGER NOT NULL DEFAULT 3600 CHECK (retry_max_delay_seconds BETWEEN 60 AND 86400),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by UUID REFERENCES platform_admins(id) ON DELETE SET NULL,
    version BIGINT NOT NULL DEFAULT 0
);

INSERT INTO mail_provider_config (id)
VALUES (1)
ON CONFLICT (id) DO NOTHING;

CREATE TABLE IF NOT EXISTS mail_templates (
    code VARCHAR(64) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(400),
    subject_template VARCHAR(255) NOT NULL,
    html_body TEXT NOT NULL,
    text_body TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by UUID REFERENCES platform_admins(id) ON DELETE SET NULL,
    version BIGINT NOT NULL DEFAULT 0
);

INSERT INTO mail_templates (code, name, description, subject_template, html_body, text_body, is_active)
VALUES
    (
        'TEST_EMAIL',
        'Correo de Prueba de Plataforma',
        'Verifica la conectividad, autenticación y entregabilidad del proveedor de correo configurado.',
        '[{{brandName}}] Prueba de correo transaccional',
        '<h2 style="margin:0 0 12px;color:#0f172a;">Conexión de correo verificada</h2><p style="margin:0 0 12px;color:#334155;">Este es un envío de diagnóstico ejecutado desde el panel Backoffice de <strong>{{brandName}}</strong>.</p><p style="margin:0;color:#475569;">Proveedor activo: <strong>{{provider}}</strong><br/>Fecha UTC: {{timestampUtc}}</p>',
        'Conexión de correo verificada en {{brandName}}. Proveedor: {{provider}}. Fecha UTC: {{timestampUtc}}.',
        TRUE
    ),
    (
        'AUTH_PASSWORD_RESET',
        'Recuperación de Contraseña',
        'Envía un enlace temporal de un solo uso para restablecer la contraseña del usuario en el ERP.',
        'Restablece tu contraseña en {{brandName}}',
        '<h2 style="margin:0 0 12px;color:#0f172a;">Hola, {{userName}}</h2><p style="margin:0 0 12px;color:#334155;">Recibimos una solicitud para restablecer la contraseña de tu cuenta{{#if tenantName}} en <strong>{{tenantName}}</strong>{{/if}}.</p><p style="margin:20px 0;"><a href="{{resetUrl}}" style="display:inline-block;padding:12px 20px;background:#2563eb;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;">Restablecer contraseña</a></p><p style="margin:0 0 8px;color:#475569;font-size:13px;">Este enlace expira en {{expiresMinutes}} minutos y solo puede usarse una vez.</p><p style="margin:0;color:#64748b;font-size:12px;">Si no solicitaste este cambio, puedes ignorar este mensaje.</p>',
        'Hola {{userName}}. Solicitud de restablecimiento de contraseña{{#if tenantName}} en {{tenantName}}{{/if}}. Abre este enlace (expira en {{expiresMinutes}} min): {{resetUrl}}',
        TRUE
    ),
    (
        'ONBOARDING_WELCOME',
        'Bienvenida de Nuevo Negocio',
        'Confirma la creación exitosa de un negocio en el sistema y entrega su enlace directo de acceso.',
        '¡Bienvenido a {{brandName}}, {{tenantName}}!',
        '<h2 style="margin:0 0 12px;color:#0f172a;">¡Tu espacio en {{brandName}} está listo!</h2><p style="margin:0 0 12px;color:#334155;">Hola <strong>{{ownerName}}</strong>, el negocio <strong>{{tenantName}}</strong> ({{verticalLabel}}) fue creado correctamente.</p><p style="margin:20px 0;"><a href="{{loginUrl}}" style="display:inline-block;padding:12px 20px;background:#2563eb;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;">Ingresar a mi negocio</a></p><p style="margin:0;color:#475569;font-size:13px;">Guarda tu enlace directo: <a href="{{loginUrl}}" style="color:#2563eb;">{{loginUrl}}</a></p>',
        'Hola {{ownerName}}, tu negocio {{tenantName}} ({{verticalLabel}}) ya está activo en {{brandName}}. Ingresa en: {{loginUrl}}',
        TRUE
    )
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS mail_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID,
    template_code VARCHAR(64) NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    effective_recipient_email VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    html_body TEXT,
    text_body TEXT,
    contains_secret BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(24) NOT NULL CHECK (status IN ('QUEUED', 'SENDING', 'SENT', 'RETRY_SCHEDULED', 'FAILED', 'CANCELLED')),
    provider VARCHAR(20),
    provider_message_id VARCHAR(255),
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 4,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    sent_at TIMESTAMP WITH TIME ZONE,
    last_error TEXT,
    idempotency_key VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mail_messages_queue
    ON mail_messages(status, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_mail_messages_created_at
    ON mail_messages(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_mail_messages_recipient
    ON mail_messages(recipient_email);
CREATE INDEX IF NOT EXISTS idx_mail_messages_template
    ON mail_messages(template_code);
CREATE UNIQUE INDEX IF NOT EXISTS uq_mail_messages_idempotency
    ON mail_messages(idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS mail_delivery_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mail_message_id UUID NOT NULL REFERENCES mail_messages(id) ON DELETE CASCADE,
    attempt_number INTEGER NOT NULL,
    provider VARCHAR(20) NOT NULL,
    status VARCHAR(24) NOT NULL CHECK (status IN ('SUCCESS', 'TRANSIENT_ERROR', 'PERMANENT_ERROR')),
    provider_message_id VARCHAR(255),
    error_code VARCHAR(80),
    error_message TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    attempted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mail_delivery_attempts_msg
    ON mail_delivery_attempts(mail_message_id, attempt_number);

INSERT INTO platform_settings (setting_key, setting_value, value_type, description)
VALUES
    ('housekeeping.event_publication_retention_days', '30', 'NUMBER', 'Días de retención para eventos completados en event_publication (7 a 365)'),
    ('housekeeping.refresh_tokens_retention_days', '7', 'NUMBER', 'Días de retención para refresh_tokens y platform_refresh_tokens expirados o revocados (1 a 90)'),
    ('housekeeping.mail_messages_retention_days', '90', 'NUMBER', 'Días de retención para historial terminal de mail_messages e intentos (7 a 365)'),
    ('housekeeping.password_reset_tokens_retention_days', '7', 'NUMBER', 'Días de retención para tokens de recuperación de contraseña expirados o usados (1 a 90)')
ON CONFLICT (setting_key) DO NOTHING;
