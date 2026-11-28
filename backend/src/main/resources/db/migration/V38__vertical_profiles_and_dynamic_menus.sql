-- Sprint 10: Rubros de negocio y estructura dinámica de menú de 2 niveles por rubro
CREATE TABLE IF NOT EXISTS vertical_profiles (
    code VARCHAR(40) PRIMARY KEY,
    display_name VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    coming_soon BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 1,
    default_cancellation_policy VARCHAR(64) NOT NULL DEFAULT 'KITCHEN_PREP_CHECK',
    capabilities_json TEXT NOT NULL,
    labels_json TEXT NOT NULL,
    menu_sections_json TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
