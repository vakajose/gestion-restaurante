-- TASK-919: Limpieza agnóstica de seeders base (permisos, programas, roles por rubro y Catálogo Completo)

-- 1. Unificar "Carta Completa" -> "Catálogo Completo" en listas automáticas existentes
UPDATE daily_menus
SET name = 'Catálogo Completo',
    description = 'Lista automática con el catálogo completo activo'
WHERE is_full_catalog = TRUE
  AND name = 'Carta Completa';

-- 2. Retirar rol de sistema KITCHEN en empresas de rubros distintos a RESTAURANT que no tengan usuarios asignados
DELETE FROM roles r
WHERE r.code = 'KITCHEN'
  AND r.is_system = TRUE
  AND EXISTS (
      SELECT 1 FROM tenants t
      WHERE t.id = r.tenant_id
        AND UPPER(t.business_vertical) <> 'RESTAURANT'
  )
  AND NOT EXISTS (
      SELECT 1 FROM app_users u
      WHERE u.tenant_id = r.tenant_id
        AND UPPER(u.role) = 'KITCHEN'
  );

-- 3. Actualizar nombres/descripciones del catálogo maestro de programas
UPDATE system_programs
SET default_label = 'Monitor de Preparación (KDS)'
WHERE code = 'POS_KDS';

UPDATE system_programs
SET default_label = 'Listas de Venta / Menús',
    default_short_label = 'Listas'
WHERE code = 'CATALOG_MENUS';

UPDATE system_programs
SET default_label = 'Materias Primas',
    default_short_label = 'Mat. Primas'
WHERE code = 'CATALOG_RECIPES';

-- 4. Actualizar nombres/descripciones de permisos semilla hacia terminología multi-vertical
UPDATE permissions SET name = 'Crear y Cobrar Ventas', description = 'Permite registrar nuevos pedidos y procesar cobros' WHERE code = 'pos:order_create';
UPDATE permissions SET name = 'Aplicar Descuentos y Cortesías', description = 'Autoriza aplicar descuentos manuales o promociones sobre pedidos' WHERE code = 'pos:discount_apply';
UPDATE permissions SET name = 'Anular Ítems o Tickets', description = 'Permite anular ítems o tickets ya registrados' WHERE code = 'pos:void_item';
UPDATE permissions SET name = 'Monitor de Preparación (KDS)', description = 'Permite ver y despachar pedidos en el monitor de preparación' WHERE code = 'pos:kds';
UPDATE permissions SET description = 'Permite modificar el precio unitario final de ítems en POS' WHERE code = 'pos:price_override';
UPDATE permissions SET name = 'Ver Catálogo', description = 'Permite consultar categorías, productos, servicios, combos y materias primas' WHERE code = 'catalog:read';
UPDATE permissions SET description = 'Permite crear o editar productos, servicios, composiciones (BOM), complementos y precios' WHERE code = 'catalog:write';
UPDATE permissions SET description = 'Permite registrar saldos iniciales de ítems y materias primas en almacén' WHERE code = 'inventory:stock_initial';
UPDATE permissions SET description = 'Permite ingresar facturas de compra y recepción de lotes' WHERE code = 'inventory:purchase';
