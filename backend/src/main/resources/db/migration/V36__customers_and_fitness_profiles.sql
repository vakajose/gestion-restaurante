-- ============================================================================
-- V36__customers_and_fitness_profiles.sql
-- TASK-908 (ADR-0038): Directorio maestro transversal de clientes/socios
-- y extensión opcional 1:1 de perfil fitness (Sin columnas antropométricas:
-- peso/altura/objetivo quedan diferidos a PB-097).
-- ============================================================================

CREATE TABLE IF NOT EXISTS customers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    home_branch_id UUID NULL,
    document_type VARCHAR(20) NOT NULL DEFAULT 'CI',
    document_number VARCHAR(40) NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(30) NULL,
    email VARCHAR(150) NULL,
    birth_date DATE NULL,
    photo_url VARCHAR(500) NULL,
    notes TEXT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_customers_document_type
        CHECK (document_type IN ('CI', 'NIT', 'PASSPORT', 'OTHER')),
    CONSTRAINT chk_customers_status
        CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_customers_tenant_document
    ON customers (tenant_id, UPPER(TRIM(document_number)))
    WHERE document_number IS NOT NULL AND TRIM(document_number) <> '';

CREATE INDEX IF NOT EXISTS idx_customers_tenant_status_name
    ON customers (tenant_id, status, LOWER(full_name));

CREATE TABLE IF NOT EXISTS customer_fitness_profiles (
    customer_id UUID PRIMARY KEY REFERENCES customers(id) ON DELETE CASCADE,
    tenant_id UUID NOT NULL,
    emergency_contact_name VARCHAR(120) NULL,
    emergency_contact_phone VARCHAR(30) NULL,
    medical_notes TEXT NULL,
    medical_clearance_until DATE NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_customer_fitness_profiles_tenant
    ON customer_fitness_profiles (tenant_id);
