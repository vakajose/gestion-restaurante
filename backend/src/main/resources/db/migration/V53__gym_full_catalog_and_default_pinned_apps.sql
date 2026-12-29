-- V53__gym_full_catalog_and_default_pinned_apps.sql
-- Habilita todas las funciones de catálogo (Listas de Venta, Complementos, Materias Primas) para el rubro GYM
-- y agrega la configuración editable de accesos fijados por defecto (PB-108 / Option B) en vertical_profiles.

INSERT INTO vertical_programs (vertical_code, program_code, is_default_enabled) VALUES
('GYM', 'CATALOG_MENUS', TRUE),
('GYM', 'CATALOG_MODIFIERS', TRUE),
('GYM', 'CATALOG_RECIPES', TRUE)
ON CONFLICT (vertical_code, program_code) DO UPDATE SET is_default_enabled = TRUE;

ALTER TABLE vertical_profiles
    ADD COLUMN IF NOT EXISTS default_pinned_apps_json TEXT;

UPDATE vertical_profiles
SET default_pinned_apps_json = '["pos","cash-control","catalog","inventory","finance","company"]'
WHERE code = 'RESTAURANT'
  AND default_pinned_apps_json IS NULL;

UPDATE vertical_profiles
SET default_pinned_apps_json = '["gym-reception","gym-kiosk","customers","pos","cash-control","gym-plans"]'
WHERE code = 'GYM'
  AND default_pinned_apps_json IS NULL;

UPDATE vertical_profiles
SET default_pinned_apps_json = '["pos","cash-control","catalog","inventory","customers","finance"]'
WHERE code = 'RETAIL'
  AND default_pinned_apps_json IS NULL;
