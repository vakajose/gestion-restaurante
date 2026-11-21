-- Sprint 8 (TASK-801 / PB-072): Identidad de vertical de negocio por tenant (RESTAURANT activo por defecto)
ALTER TABLE tenants
    ADD COLUMN IF NOT EXISTS business_vertical VARCHAR(40) NOT NULL DEFAULT 'RESTAURANT';
