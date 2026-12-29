-- ============================================================================
-- V33__rate_limiting_platform_settings.sql
-- Parámetros configurables en caliente para Rate Limiting adaptativo en
-- endpoints públicos sensibles de autenticación y onboarding (TASK-904 / PB-088).
-- ============================================================================

INSERT INTO platform_settings (setting_key, setting_value, value_type, description)
VALUES
    ('security.rate_limit.enabled', 'true', 'BOOLEAN', 'Activa o desactiva el Rate Limiting adaptativo en endpoints de autenticación y onboarding'),
    ('security.rate_limit.login_per_account_per_minute', '10', 'NUMBER', 'Máximo de intentos de login por minuto por clave compuesta (IP + tenant/cuenta) sin bloquear NAT de sucursales'),
    ('security.rate_limit.login_per_ip_per_minute', '60', 'NUMBER', 'Techo amplio de intentos de login por minuto por dirección IP'),
    ('security.rate_limit.refresh_per_ip_per_minute', '120', 'NUMBER', 'Máximo de renovaciones de sesión (/refresh) por minuto por dirección IP'),
    ('security.rate_limit.onboarding_per_ip_per_hour', '10', 'NUMBER', 'Máximo de registros de nuevas empresas (/onboarding) por hora por dirección IP'),
    ('security.rate_limit.check_slug_per_ip_per_minute', '60', 'NUMBER', 'Máximo de consultas de disponibilidad de slug/NIT por minuto por dirección IP')
ON CONFLICT (setting_key) DO NOTHING;
