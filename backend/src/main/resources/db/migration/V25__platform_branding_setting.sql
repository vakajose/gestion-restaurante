-- ============================================================================
-- V25__platform_branding_setting.sql
-- TASK-706 (PB-003): Parámetro global de marca/branding dinámico en
-- platform_settings (fallback por defecto 'Tecton').
-- ============================================================================

INSERT INTO platform_settings (setting_key, setting_value, value_type, description)
VALUES (
    'platform.brand_name',
    'Tecton',
    'STRING',
    'Nombre comercial o marca visible de la plataforma SaaS (título, encabezados y pantallas de acceso)'
)
ON CONFLICT (setting_key) DO NOTHING;
