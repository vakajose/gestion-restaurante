-- ============================================================================
-- V58__customers_address_column.sql
-- TASK-1065: Columna opcional address en customers para ficha CRM multi-vertical.
-- ============================================================================

ALTER TABLE customers
    ADD COLUMN IF NOT EXISTS address VARCHAR(255) NULL;
