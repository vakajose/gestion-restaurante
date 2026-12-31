---
title: "ADR-0044: Redefinición Estandarizada de Inventario — Árbol de Categorías, Maestro Único sin Legacy, Presentaciones, Lotes FEFO/FIFO y Costeo Dual"
category: "adr"
adr_number: "0044"
status: "accepted"
date: "2026-12-28"
tags:
  - adr
  - inventory
  - catalog
  - pos
  - analytics
  - lots
  - fefo
  - wac
  - dexie
  - sprint-10
---

# ADR-0044: Redefinición Estandarizada de Inventario — Árbol de Categorías, Maestro Único sin Legacy, Presentaciones, Lotes FEFO/FIFO y Costeo Dual

- **Módulos Afectados:** `modules.inventory`, `core.inventory`, `modules.catalog`, `modules.pos`, `modules.analytics`, `modules.configuration`, `modules.company`, `frontend`, `backoffice-frontend`
- **Relacionado con:** `PB-100` (`INI-02`), [ADR-0003](./0003_offline_first_dexie_sync.md), [ADR-0006](./0006_datetime_and_timezone_handling.md), [ADR-0015](./0015_daily_menus_and_flexible_dish_inventory.md), [ADR-0037](./0037_design_system_v31_curated_themes_transparent_shell_and_drawers.md), [ADR-0039](./0039_entity_lifecycle_soft_delete_and_dependency_impact.md)

---

## 1. Contexto

El módulo `modules.inventory` evolucionó incrementalmente desde un control básico de ingredientes gastronómicos (`V1`–`V9`) hacia un puente desacoplado (`V27`). Antes de la salida comercial a producción y ante los requerimientos operativos reales de clientes multi-vertical (especialmente **Gimnasio/Retail** y **Restaurante**), la auditoría arquitectónica identificó seis brechas frente a los estándares ERP (**Odoo Inventory**, **ERPNext Stock**, **SAP MM**) y contables (**NIC 2 / IAS 2** vs **NIC 16 / IAS 16**):

1. **Identidad fragmentada en almacén:** `branch_stock` y `kardex_movements` mantenían tres claves foráneas paralelas (`dish_id`, `ingredient_id`, `inventory_item_id`), mientras `dishes` carecía de `inventory_item_id`, desincronizando ventas directas `1:1` y excluyendo productos terminados de `/api/v1/inventory/stock` y `/reports`.
2. **Duplicidad pre-producción (`ingredients` vs `inventory_items`):** Existían dos pantallas y dos entidades maestras para insumos (`/catalog?tab=ingredients` y `/inventory`), generando botones artificiales de vinculación y entradas duplicadas en la Papelera Centralizada (`/company?tab=trash`).
3. **Stock escalar redundante en ficha maestra:** `inventory_items.current_stock` permitía sobreescrituras fuera de Kardex y colisionaba con la realidad multi-sucursal (`branch_stock`).
4. **Ausencia de Lotes formales, Fechas de Vencimiento, Códigos de Barras y Presentaciones de Compra:** `inventory_batch_loads` modela documentos de recepción, no lotes trazables con `expiration_date`, costo por lote ni conversión automática `Caja × N -> Unidad Base`.
5. **Falta de Categorización Jerárquica de Almacén e Insumos Operativos Indirectos:** No existía un árbol multinivel tipo Plan de Cuentas en inventario ni tipificación explícita para consumibles indirectos no proporcionales al plato/servicio (carbón, aceite de freidora, magnesio, desinfectante, papel térmico).
6. **Fricción en altas iniciales masivas y conteos físicos:** Los clientes nuevos requieren dar de alta decenas o cientos de artículos con o sin lector de código de barras sin perder avances ni depender de infraestructuras externas de almacenamiento para plantillas.

---

## 2. Decisiones Arquitectónicas

### 2.1. Separación Conceptual de Dominios y 3 Niveles de Adopción (Progressive Disclosure)
1. **Separación estricta NIC 2 vs POS Comercial vs NIC 16:**
   - **Catálogo y POS (`modules.catalog` + `modules.pos`):** Gobiernan la oferta comercial vendible y los cupos diarios de Listas de Venta ([ADR-0015](./0015_daily_menus_and_flexible_dish_inventory.md)). Un cliente **Nivel 0 (Solo Ventas/Servicios)** opera 100% desacoplado sin requerir el módulo de Inventario.
   - **Inventario (`modules.inventory` — NIC 2):** Único dueño de los bienes almacenables consumibles o vendibles, con **4 naturalezas estándar**:
     - `MERCHANDISE` (*Mercadería / Producto Terminado* para reventa directa).
     - `RAW_MATERIAL` (*Insumo Directo / Materia Prima* para recetas BOM y extras).
     - `PACKAGING` (*Empaque / Descartable* por unidad despachada).
     - `OPERATIONAL_SUPPLY` (*Insumo / Suministro Operativo Indirecto*: carbón, aceite de freidora, magnesio, limpieza; no vendible, descargado al gasto por *Consumo Operativo* o *Conteo Periódico*).
   - **Activos Fijos (`NIC 16` — Futuro `modules.assets`):** Máquinas, mancuernas y equipos depreciables quedan excluidos del stock corriente; `kardex_movements` incorpora el motivo `INTERNAL_CAPITALIZATION` como frontera limpia de integración futura.
2. **Motor Único Interno para Clientes Simples (Nivel 1) y Avanzados (Nivel 2):**
   - El cliente **Nivel 1 (Stock Simple)** usa altas rápidas con códigos automáticos y valores por defecto (Categoría General, unidad base, sin lotes, Costo Promedio Ponderado) sobre **exactamente el mismo motor transaccional** que el cliente **Nivel 2 (Inventario Completo)**, eliminando inconsistencias y permitiendo escalar sin migraciones.
3. **Realidad Single-Sucursal vs Multi-Sucursal:**
   - La definición del artículo (`inventory_items`) pertenece al `tenant_id`; toda existencia, lote, costo promedio y movimiento Kardex pertenece obligatoriamente a un `(tenant_id, branch_id)` físico. En empresas de 1 sola sucursal la UI resuelve la sede activa de forma transparente; el total empresa es siempre $\sum \text{branch\_stock}$.

### 2.2. Limpieza Definitiva Cero-Legacy entre `modules.catalog` y `modules.inventory` (`V61`)
Dado que la plataforma aún no ha salido a producción comercial:
1. **`inventory_item_id` como única identidad de artículo en todo el sistema:**
   - En `V61`, `dishes` añade `inventory_item_id UUID NULL` e `inventory_qty_per_sale NUMERIC(12,4) NOT NULL DEFAULT 1.0000`.
   - `dish_recipes` y `modifiers` migran sus referencias hacia `inventory_item_id` (leyendo metadatos y costos vía `InventoryBridgePort` en `core.inventory.api`).
   - `branch_stock` y `kardex_movements` migran el 100% de filas históricas a `inventory_item_id NOT NULL`, con restricción canónica `UNIQUE (tenant_id, branch_id, inventory_item_id)`. Se retira del runtime de `modules.inventory` toda lógica basada en `dish_id` o `ingredient_id` y se elimina la entidad duplicada `Ingredient` junto con su duplicado en Papelera (`/company?tab=trash`).
2. **Navegación y Flujo Probado de Vendibles en Catálogo (`/catalog`):**
   - Se retira la sub-pestaña duplicada `/catalog?tab=ingredients` (*Materias Primas*) de `CatalogComponent`, App Launcher (`/apps`), `ProgramRegistryService`, `VerticalProfileCatalog` y `menuBuilder.ts` de Backoffice, así como el parámetro obsoleto `inventory.auto_sync_from_catalog`.
   - El código `CATALOG_RECIPES` (`hasRecipes`) se conserva exclusivamente como capacidad funcional que habilita el constructor de **Composición / Receta (BOM)** dentro de Productos y Complementos.
   - El **Paso 2 del Drawer de Vendibles en `/catalog`** conserva intacto su flujo probado de 3 arquetipos (*Producto Físico Directo*, *Producto Elaborado BOM*, *Servicio sin inventario*), ampliando *Físico Directo* para permitir **Crear ficha en Inventario en 1-clic** o **Vincular a artículo existente** (con multiplicador `inventoryQtyPerSale`), y conectando *Elaborado BOM* directo al Maestro Único con opción inline **`+ Crear insumo rápido`**.

### 2.3. Árbol de Categorías tipo Plan de Cuentas (`Adjacency List + Materialized Path`)
- Nueva tabla `inventory_categories` con `parent_id`, `code` jerárquico (`10`, `10.01`, `10.01.01`), `materialized_path` (`/root-uuid/child-uuid/`, `depth <= 5`), políticas heredables (`default_item_nature`, `default_track_lots`, `default_track_expiration`, `default_expiry_alert_days`, `sku_prefix`), referencias contables opcionales futuras y ciclo de vida `ADR-0039`.
- Consultas de subárbol completo en `O(1)` de índice B-Tree (`materialized_path LIKE :prefix || '%'`) sin `WITH RECURSIVE` y prevención matemática de ciclos al mover nodos.

### 2.4. Unidad Base Inmutable + Presentaciones de Compra (`PackagingConverter`)
- Todo `InventoryItem` posee una **Unidad Base** (`unit`: `UND`, `GR`, `KG`, `ML`, `LT`, etc.) inmutable tras su primer movimiento Kardex. Todos los saldos (`branch_stock`, `inventory_lots`, `kardex_movements`) se expresan exclusivamente en la Unidad Base.
- Nueva tabla `inventory_item_packagings` (`0..N` por artículo): define empaques específicos del producto (`name` ej. `"Caja x 24"`, `factor_to_base = 24`, `barcode` opcional único por tenant, `is_default_purchase`). Al registrar compras en cajas/packs, `PackagingConverter` persiste el dato documental original en `inventory_batch_load_items` y convierte automáticamente cantidades y costos unitarios a la Unidad Base en Lotes y Kardex.

### 2.5. Motor `StockLedgerEngine`, Lotes `FEFO/FIFO` y Doble `Strategy` de Costeo
```mermaid
flowchart LR
    Cmd["Comando Transaccional\n(Compra, Venta POS, Baja, Conteo)"] --> Lock["Ordenamiento por inventoryItemId\n+ SELECT FOR UPDATE (0 Deadlocks)"]
    Lock --> LotStrat["LotAllocationStrategy\n(FEFO | FIFO | NONE)"]
    LotStrat --> ValStrat["StockValuationStrategy\n(WEIGHTED_AVERAGE | LOT_ACTUAL_COST)"]
    ValStrat --> Persist["Actualizacion ACID:\ninventory_lots + branch_stock + kardex_movements"]
```

1. **Invariante de escritura única:** `PUT /api/v1/inventory/items/{id}` prohíbe modificar `currentStock`; todo cambio de saldo pasa por `StockLedgerEngine` ordenando los `inventoryItemId` ascendentemente antes de bloquear filas en `branch_stock`. Un pedido bloquea de una vez todos sus productos, primero en `branch_stock` y después en `inventory_items`, sin leer el saldo antes del bloqueo (`BUG-1111`).
2. **Lotes y Vencimientos (`inventory_lots`):**
   - Trazabilidad por `(tenant_id, branch_id, inventory_item_id, lot_code)` con `received_date` (`LocalDate`), `expiration_date` (`LocalDate` opcional/obligatoria según política), `unit_cost` propio del lote y `current_quantity`.
   - En cargas rápidas sobre artículos con `track_lots = true` sin código digitado, se autogenera `AUTO-YYYYMMDD`.
   - Parámetro `inventory.expired_lot_policy`: por defecto **`BLOCK_AUTO_DISPATCH`** (excluye lotes con `expiration_date < branchToday` en zona horaria de la sucursal según `ADR-0006` durante descargas automáticas `FEFO`), configurable a **`WARN_ONLY`**.
3. **Costeo Dual Parametrizable (`inventory.valuation_method`):**
   - **`WEIGHTED_AVERAGE` (Default):** Recalcula `WAC` en entradas con costo sin distorsión por saldos previos negativos (`max(prevQty, 0)`) y valoriza salidas al `WAC` de la sucursal, conservando intacto `inventory_lots.unit_cost` para reportería por lote.
   - **`LOT_ACTUAL_COST` (Opcional):** Valoriza cada tajada (`LotSlice`) de salida al `unit_cost` exacto del lote consumido (`FEFO/FIFO`), actualizando `branch_stock.average_unit_cost` al promedio ponderado de los lotes remanentes (con fallback a `WAC` si el ítem no usa lotes).

### 2.6. Alta Masiva con Plantilla `.xlsx` Nativa al Vuelo, Pre-Validación Batch y Borrador Local Dexie
1. **Plantilla Oficial sin Buckets Externos:** Generación y lectura `.xlsx` nativa en backend Java mediante `org.dhatim:fastexcel` y `fastexcel-reader` (`0 KB` en el bundle frontend), incluyendo una 2.ª hoja con las Categorías, Naturalezas y Unidades reales del inquilino, además de soporte `.csv` (`UTF-8 BOM`) y pegado `Ctrl+V` en cuadrícula.
2. **Pre-Validación (`Dry-Run`) y Commit Idempotente:** `POST /api/v1/inventory/bulk-onboarding/validate` valida lotes de filas en 2 consultas SQL por conjunto (sin `N+1`), y `POST /api/v1/inventory/bulk-onboarding/commit` ejecuta el alta atómica con `clientBatchId`.
3. **Persistencia Local de Sesión en PC (`Dexie.js` DAL):** Tabla local `inventoryDrafts` encapsulada en `LocalInventoryDraftRepository` para autoguardar el progreso en cuadrículas de *Alta Masiva*, *Recepción de Compra* y *Conteo Físico Ágil (1 sesión)*.

### 2.7. Reportería Consolidada (`/reports` — `modules.analytics`)
`InventoryPublicApi` expone proyecciones desacopladas para tres reportes interactivos e imprimibles en `/reports`:
1. **Stock Actual y Valorización Ponderada** (todos los artículos del almacén, filtro de subárbol de categoría, naturaleza y vista por sucursal o consolidado empresa).
2. **Control de Lotes, Costos por Lote y Semáforo de Vencimientos** (`Costo Lote` vs `Costo Ponderado WAC`, lotes vencidos y por vencer en `N` días).
3. **Resumen Valorizado de Movimientos** (Compras, Ventas POS, Consumos Operativos Indirectos, Mermas/Vencimientos y Ajustes de Conteo Físico).

---

## 3. Consecuencias

### Positivas
- Unificación 100% estándar (`NIC 2`) sobre un único Maestro de Artículos sin deuda legacy antes de producción, manteniendo intacto el desacoplamiento de clientes Nivel 0 (Solo POS) y la simplicidad de clientes Nivel 1.
- Cobertura completa de operación real en Gimnasio, Retail y Restaurante: compra en cajas con venta unitaria, lotes con caducidad `FEFO`, insumos indirectos (carbón/magnesio/limpieza), alta masiva rápida con `.xlsx` sin buckets externos y reportería dual de costos.

### Mitigaciones
- La eliminación de la pestaña duplicada *Materias Primas* y de la entidad `Ingredient` exige actualizar de forma exhaustiva las suites unitarias, de integración (`Catalog`, `Inventory`, `POS`, `RecycleBin`) y los specs E2E Playwright POM relacionados.
