-- Política única al agotarse (ADR-0045 §4.3, TASK-1128).
-- inventory.stockout_policy reemplaza a inventory.deduction_mode e inventory.allow_negative_stock.
-- Equivalencia (P6): estricto -> BLOCK, permisivo -> WARN_ALLOW, aislado/manual -> NOT_CONTROLLED.
-- Un modo estricto con stock negativo permitido ya vendía sin existencias: queda en WARN_ALLOW.
-- Los valores antiguos no se borran para que una vuelta atrás los siga encontrando.

WITH legacy AS (
    SELECT t.id AS tenant_id,
           COALESCE(
               (SELECT UPPER(TRIM(v.parameter_value)) FROM system_parameter_values v
                 WHERE v.parameter_key = 'inventory.deduction_mode' AND v.scope = 'TENANT' AND v.tenant_id = t.id),
               (SELECT UPPER(TRIM(v.parameter_value)) FROM system_parameter_values v
                 WHERE v.parameter_key = 'inventory.deduction_mode' AND v.scope = 'GLOBAL')
           ) AS parameter_mode,
           (SELECT UPPER(TRIM(s.setting_value)) FROM tenant_settings s
             WHERE s.tenant_id = t.id AND s.setting_key = 'INVENTORY_DEDUCTION_MODE') AS setting_mode,
           COALESCE(
               (SELECT LOWER(TRIM(v.parameter_value)) FROM system_parameter_values v
                 WHERE v.parameter_key = 'inventory.allow_negative_stock' AND v.scope = 'TENANT' AND v.tenant_id = t.id),
               (SELECT LOWER(TRIM(v.parameter_value)) FROM system_parameter_values v
                 WHERE v.parameter_key = 'inventory.allow_negative_stock' AND v.scope = 'GLOBAL'),
               'false'
           ) AS allow_negative
    FROM tenants t
), effective AS (
    -- Misma precedencia que tenía el backend: un modo no permisivo del parámetro, luego el ajuste antiguo.
    SELECT tenant_id,
           allow_negative,
           CASE
               WHEN parameter_mode IS NOT NULL AND parameter_mode <> 'AUTOMATIC_PERMISSIVE' THEN parameter_mode
               ELSE COALESCE(NULLIF(setting_mode, ''), parameter_mode, 'AUTOMATIC_PERMISSIVE')
           END AS mode
    FROM legacy
), converted AS (
    SELECT tenant_id,
           CASE
               WHEN mode = 'MANUAL_ISOLATED' THEN 'NOT_CONTROLLED'
               WHEN mode = 'AUTOMATIC_PERMISSIVE' OR allow_negative = 'true' THEN 'WARN_ALLOW'
               ELSE 'BLOCK'
           END AS policy
    FROM effective
)
INSERT INTO system_parameter_values (parameter_key, scope, tenant_id, parameter_value, audit_reason)
SELECT 'inventory.stockout_policy', 'TENANT', tenant_id, policy, 'Migración V70: política única al agotarse'
FROM converted
WHERE policy <> 'WARN_ALLOW';
