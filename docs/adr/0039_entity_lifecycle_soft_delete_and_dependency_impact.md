---
title: "ADR-0039: Gobernanza Transversal de Ciclo de Vida, Soft Delete y Evaluación Pre-Vuelo de Impacto en Dependencias"
category: "adr"
tags:
  - adr
  - lifecycle
  - soft-delete
  - catalog
  - inventory
  - gym
  - modulith
  - sdd
last_updated: "2026-12-10"
status: "accepted"
---

# ADR-0039: Gobernanza Transversal de Ciclo de Vida, Soft Delete (`deleted_at`) y Evaluación Pre-Vuelo de Impacto en Dependencias

> **Hito de Backlog:** [`PB-105`](../project/product_backlog/01_prioridad_p1_alta.md#pb-105) *(absorbe `PB-056`)*  
> **Iniciativa:** `INI-03` — Rendimiento, Capacidad, Seguridad, Resiliencia e Integridad de Datos  
> **Alcance:** Transversal por oleadas modulares (Oleada 1 especificada: Catálogo/POS/Inventario; Oleadas 2 y 3 pendientes de análisis y especificación por módulo).

---

## Contexto

Actualmente el proyecto carece de una política uniforme para diferenciar **disponibilidad operativa**, **deshabilitación temporal** y **eliminación definitiva**:

1. **Ausencia de `deleted_at` en todo el esquema:** Ninguna entidad maestra posee eliminación lógica separada de `is_active`.
2. **Mezcla de semánticas:**
   - En `dishes` (vendibles) no existe `DELETE`; `DishPriceDto.isAvailable` mezcla `dish.isActive()` con la disponibilidad por sucursal (`branch_dishes.is_available`), y `/catalog` carga `includeInactive = true` sin filtro de estado.
   - En `combos` y `daily_menus`, `DELETE` muta `is_active = false` sin distinguir pausa temporal de eliminación.
   - En `categories`, `ingredients`, `modifier_groups`, `pricing_rules` y `roles`, `DELETE` ejecuta borrado físico directo, lo cual falla ante claves foráneas `ON DELETE RESTRICT` (ej. `kardex_movements`, `branch_stock`, `order_items`) o elimina relaciones silenciosamente sin advertir al operador.
3. **Dependencias en cascada sin visibilidad:** Pausar o eliminar un vendible, materia prima, complemento o plan puede dejar inconsistentes a combos obligatorios (`FIXED` o `CHOICE` con `minSelections`), recetas `RECIPE_BOM_STRICT`, listas de venta, triggers de membresías o reglas de precios sin que el usuario conozca el impacto antes de confirmar.

---

## Decisión

### 1. Modelo Canónico de 3 Estados en Entidades Maestras

Toda entidad maestra elegible separa explícitamente tres dimensiones ortogonales:

| Dimensión | Columnas / Atributos | Significado Operativo | Visibilidad en Listas | Participación en Procesos Futuros |
| :--- | :--- | :--- | :--- | :--- |
| **1. Disponibilidad operativa** *(donde aplique)* | `branch_dishes.is_available`, `shift_menu_items.is_sold_out` | Agotado o no disponible hoy en una sucursal/turno | Visible en Catálogo y POS (marcado como Agotado) | Bloqueado temporalmente en venta de la sucursal/turno |
| **2. Habilitación / Pausa** | `is_active` (`BOOLEAN`) o `status = INACTIVE` | Baja temporal explícita y reversible (ej. producto de temporada) | **Visible en administración** (con badge y filtro de estado) | Excluido de POS, nuevos turnos y selectores activos; **evalúa impacto en dependientes** |
| **3. Eliminación suave (`Soft Delete`)** | `deleted_at TIMESTAMPTZ NULL`, `deleted_by UUID NULL` | Baja definitiva para toda operación futura conservando historial | **Oculto** en todas las pantallas operativas y administrativas | Excluido de 100% de procesos futuros; consultable únicamente en **Archivados**, auditoría y reportes históricos |

> [!IMPORTANT]
> **Inmutabilidad de registros históricos:** Las entidades transaccionales y de auditoría (`orders`, `order_items`, `order_payments`, `cash_shifts`, `expenses`, `kardex_movements`, `attendance_logs`, `coach_commission_entries`, `subscription_charges`, `subscription_payments`, `tenant_audit_logs`, `platform_audit_logs`) **nunca** usan soft delete; solo admiten anulación o reverso contable auditable. Los registros efímeros/overrides (`refresh_tokens`, `system_parameter_values`, `tenant_menu_overrides`) conservan borrado físico.

---

### 2. Política de SKU (`code`) vs. Código de Barras (`barcode`)

1. **SKU interno (`code`) inmutable:** El código interno generado o asignado (`dishes.code`, `combos.code`, `inventory_items.code`) **no se recicla ni modifica** tras un soft delete. Conserva su restricción única por ámbito (`uq_dish_code_scope`, etc.).
   - Evita cascadas de renombramiento y colisiones históricas.
   - Garantiza que **restaurar un elemento desde Archivados nunca genere colisión de SKU**.
2. **Código de barras (`barcode`, cuando se incorpore):** Al representar un identificador externo de fabricante, sí utilizará índice único parcial (`WHERE deleted_at IS NULL`) para permitir re-registrar el mismo código de barras bajo un nuevo SKU tras archivar el anterior.

---

### 3. Protocolo Pre-Vuelo de Impacto en Dependencias (*Pre-Flight Impact Check*)

Antes de ejecutar una **deshabilitación (`DISABLE`)** o **eliminación suave (`DELETE`)**, el frontend consulta un endpoint uniforme de diagnóstico de solo lectura:

- `GET /api/v1/{modulo}/{recurso}/{id}/lifecycle-impact?action=DISABLE|DELETE`

#### Contrato de Respuesta Estándar (`LifecycleImpactDto`)
- `entityType`, `entityId`, `entityName`, `action` (`DISABLE` \| `DELETE`)
- `canProceed`: `boolean` (`false` si existen `blockers`)
- `blockers`: impedimentos absolutos que impiden la acción (ej. *"Es la última categoría activa"*, *"Sucursal con turno de caja abierto"*).
- `strictDependents` (🔴 **No pueden continuar sin este elemento**): lista con `entityType`, `entityId`, `entityName`, `reason`, `suggestedResolution`.
- `compatibleDependents` (🟡 **Pueden continuar funcionando con ajuste automático**): lista informativa con `entityType`, `entityId`, `entityName`, `reason`.
- `warnings`: advertencias operativas no bloqueantes (ej. *"Stock remanente de 12 unidades en Sucursal Central"*).
- `availableResolutions`: acciones seleccionables por el usuario (`PAUSE_STRICT_DEPENDENTS`, `PAUSE_ALL_DEPENDENTS`, `DETACH_AND_CONTINUE`, `REASSIGN_TO`, `ALSO_ARCHIVE_LINKED_INVENTORY`, etc.).

```mermaid
flowchart TD
    A["Usuario solicita Pausar o Eliminar"] --> B["GET .../lifecycle-impact?action=DISABLE|DELETE"]
    B --> C{"¿Existen blockers?"}
    C -- "Sí" --> D["Modal muestra bloqueos y solo permite Cerrar"]
    C -- "No" --> E{"¿Hay dependientes o alertas?"}
    E -- "No" --> F["Confirmación simple"]
    E -- "Sí" --> G["Modal muestra 🔴 Estrictos + 🟡 Compatibles + Opciones"]
    G --> H["Usuario elige resolución y confirma"]
    F --> I["DELETE o PATCH /status con resolutionPlan (ACID)"]
    H --> I
    I --> J["Aplica cambios en entidad y dependientes + invalida caché + auditoría"]
```

---

### 4. Reglas de Evaluación — Oleada 1 (Catálogo, POS e Inventario)

#### 4.1. Vendibles (`dishes`)
- **Combos (`combo_items` + `combo_item_options`):**
  - Bloque `FIXED` (o `default_dish_id == dishId` sin alternativas): si `isRequired == true` o `minSelections > 0` $\rightarrow$ 🔴 **Estricto**; si es opcional $\rightarrow$ 🟡 **Compatible**.
  - Bloque `CHOICE` o por `categoryId`: se calculan las opciones activas y no eliminadas restantes excluyendo al vendible:
    - Si `restantes < minSelections` (o `< 1` si `isRequired`) $\rightarrow$ 🔴 **Estricto** (*"Requiere mínimo N opciones y quedarían M"*).
    - Si `restantes >= minSelections` $\rightarrow$ 🟡 **Compatible** (*"Le quedan K opciones activas"*).
- **Listas de Venta (`daily_menus`) y Sesiones Abiertas (`shift_menu_items`):**
  - Al pausar o eliminar, sincronizar **todas** las sesiones abiertas (incluyendo menús manuales `INCLUDE` sin reglas, cerrando la brecha actual en `DailyMenuServiceImpl.onDishUpdated`).
  - En `OrderServiceImpl`, validar explícitamente `dish.isActive() && !dish.isDeleted()` también para ítems individuales (no solo en selecciones de combos).
- **Reglas de Precio (`pricing_rules`), Promociones (`promotions`) y Triggers Gym (`membership_plan_triggers`):** informar si referencian al vendible y ofrecer desvincular/pausar según aplique.
- **Inventario (`DISH_AS_INVENTORY_UNIT`):** consultar vía `InventoryBridgePort` si existe saldo `branch_stock > 0` (alerta informativa) y si existe `InventoryItem` espejo para ofrecer pausarlo/archivarlo opcionalmente.

#### 4.2. Grupos de Modificadores / Complementos (`modifier_groups` / `modifiers`)
- Al eliminar un grupo: listar vendibles y combos asignados separando 🔴 **Obligatorio** (`isRequired == true || minSelectable > 0`) vs 🟡 **Opcional**.
- Al eliminar una opción (`Modifier`) de un grupo: si `opcionesRestantes < minSelectable` $\rightarrow$ 🔴 **Estricto** (el grupo no podría completarse en POS).

#### 4.3. Categorías (`categories`)
- Bloqueo duro (`blocker`) si es la última categoría no eliminada del tenant.
- Si tiene vendibles o combos activos/pausados (no eliminados): mostrarlos y ofrecer **reasignarlos a otra categoría destino (`REASSIGN_TO`)** antes de archivar. Los vendibles ya eliminados (`deleted_at IS NOT NULL`) **no bloquean** el archivo de la categoría.

#### 4.4. Combos (`combos`) y Listas de Venta (`daily_menus`)
- Separar `is_active` (pausa visible) de `deleted_at` (archivo oculto).
- En `daily_menus`: impedir archivar `Catálogo Completo` (`is_full_catalog = true`) y advertir/bloquear si está asignada a una sesión de servicio abierta hoy.

#### 4.5. Relación Bidireccional Catálogo $\leftrightarrow$ Inventario (`ingredients` $\leftrightarrow$ `inventory_items`)
Respetando estrictamente los límites de Spring Modulith mediante los puertos existentes en `core.inventory.api`:
- **`InventoryBridgePort` (`catalog` $\rightarrow$ `inventory`):**
  - Consultar saldo actual en `branch_stock` (`inventoryItemId` / `dishId`) para alertas de impacto.
  - Propagación opcional de pausa/archivo hacia `InventoryItem` únicamente si el usuario lo selecciona en el modal.
- **`CatalogBridgePort` / `ConsumptionResolverPort` (`inventory` $\rightarrow$ `catalog`):**
  - Consultar qué `Ingredient` y qué `Dish` con `RECIPE_BOM_STRICT` dependen de un `inventoryItemId` al pausar/archivar desde Inventario (🔴 **Estricto**).
  - Ignorar registros con `deleted_at IS NOT NULL` al crear/vincular automáticamente desde `CatalogBridgeAdapter`.
- **Al pausar/archivar `Ingredient`:** mostrar 🔴 vendibles elaborados `RECIPE_BOM_STRICT` y 🟡 modificadores con `ingredient_id`, ofreciendo pausar los vendibles o quitar/reemplazar la materia prima en sus recetas. Si está vinculado a `InventoryItem`, mostrar saldo actual y ofrecer mantener o pausar/archivar el artículo de almacén.

---

### 5. Vista de Archivados y Restauración

- Pantalla liviana de consulta directa (**Archivados / Eliminados**), accesible desde administración sin sobrecargar el flujo diario.
- Muestra registros con `deleted_at IS NOT NULL` filtrables por tipo de entidad y búsqueda, con fecha y usuario que archivó.
- **Acción Restaurar (`POST .../restore`):** limpia `deleted_at` / `deleted_by` y deja el registro en estado **`is_active = false` (pausado)** por defecto para que el operador verifique precios, recetas o stock antes de reactivarlo al POS (momento en que se re-valida cuota del plan SaaS).

---

### 6. Hoja de Ruta Modular (Adopción Progresiva por Oleadas)

Para evitar un cambio monolítico de alto riesgo, la implementación se divide en 3 oleadas independientes:

| Oleada | Módulos / Entidades | Estado de Especificación |
| :---: | :--- | :--- |
| **Oleada 1** | **Catálogo, POS e Inventario:** `dishes`, `combos`, `categories`, `ingredients`, `modifier_groups`, `daily_menus`, `inventory_items` + `<app-lifecycle-impact-modal>` + vista **Archivados** | **Implementada y verificada** (Sprint 10: `TASK-1025`–`TASK-1028`, migración `V48`, `363` `@Test` Backend / `655` tests ERP Frontend) |
| **Oleada 2** | **Gimnasio, CRM y Motor Comercial:** `membership_plans`, `customers`, `coaches`, `pricing_rules`, `promotions` | **Pendiente de análisis y especificación detallada** (`TASK-1029`) |
| **Oleada 3** | **Estructura, Seguridad y Reportería:** `branches`, `app_users`, `roles`, `report_templates` | **Pendiente de análisis y especificación detallada** (`TASK-1030`) |

---

## Consecuencias

- **Positivas:** Cero pérdida de integridad referencial en ventas/Kardex/auditoría; UX consistente con un único modal reutilizable; restauración libre de colisiones de SKU; aislamiento modular verificado por `ApplicationModules.verify()`.
- **Trade-offs:** Las consultas JPA de entidades maestras deben filtrar explícitamente `deleted_at IS NULL` (y las consultas históricas/Kardex seguirán pudiendo resolver por ID para mostrar nombres y revertir movimientos).
