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
last_updated: "2026-12-11"
status: "accepted"
---

# ADR-0039: Gobernanza Transversal de Ciclo de Vida, Soft Delete (`deleted_at`) y Evaluación Pre-Vuelo de Impacto en Dependencias

> **Hito de Backlog:** [`PB-105`](../project/product_backlog/01_prioridad_p1_alta.md#pb-105) *(absorbe `PB-056`)*  
> **Iniciativa:** `INI-03` — Rendimiento, Capacidad, Seguridad, Resiliencia e Integridad de Datos  
> **Alcance:** Transversal por oleadas modulares (Oleada 1 implementada y verificada con `V48`; Oleadas 2 y 3 + Papelera Centralizada en Empresa y RBAC granular especificadas y aprobadas para construcción).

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

### 5. Papelera Centralizada en Empresa, RBAC Granular y Restauración Segura

1. **Papelera Centralizada en Empresa (`/company`):**
   - Para el usuario operativo el *soft delete* equivale a una eliminación definitiva; por ello **no** debe contaminar la UX diaria de cada módulo. Toda recuperación de registros eliminados se centraliza en una única sección **Papelera** dentro de **Empresa** *(consolidada además con pestañas de Empresa, Sucursales y Usuarios/Permisos en `PB-108`)*, organizada por **Módulo** y **Tipo de elemento**, con búsqueda, fecha/autor del archivo y acción **Restaurar**.
   - *(Ajuste transversal `TASK-1044`)* Retira los botones/modales locales de *Archivados* de Catálogo/Inventario (entregados inicialmente en `TASK-1028`) en favor de la Papelera única en Empresa.
2. **Gobernanza RBAC Granular (`*:delete` y `company:recycle_bin`):**
   - Toda operación de *soft delete* exige un permiso explícito por recurso (`catalog:delete`, `inventory:delete`, `customers:delete`, `subscriptions:delete`, `coaches:delete`, `pricing:delete`, `users:delete`, `roles:delete`, `reporting:delete`) más `company:recycle_bin` para ver/restaurar en Papelera.
   - Asignados **por defecto únicamente a `ADMIN_TENANT` / `SUPERADMIN`**, quedando disponibles en la matriz de roles para delegación explícita.
3. **Regla de Restauración (`POST .../restore`):**
   - Limpia `deleted_at` / `deleted_by` y devuelve el registro en estado **pausado (`is_active = false` / `status = INACTIVE`)** para que el administrador valide precios, recetas, stock o límites de suscripción SaaS antes de reactivarlo.
   - **Validación obligatoria de colisión de claves únicas externas:** Si tras archivar se registró un nuevo elemento activo con el mismo dato único externo (ej. `barcode`, `CI`/`NIT`, `email`/`username`, `role.code`, `report_template.code`), **se bloquea la restauración** informando el conflicto existente. Los **SKUs internos (`code`)** nunca se reciclan y quedan reservados permanentemente.

---

### 6. Reglas de Evaluación — Oleada 2 (Gimnasio, CRM y Motor Comercial)

#### 6.1. Planes de Membresía (`membership_plans`)
- **Pausar (`is_active = false`):** Visible en administración (con filtro Activos/Pausados), excluido de nuevas suscripciones manuales y activadores POS. Las suscripciones ya vigentes (`ACTIVE`, `FROZEN`, `SCHEDULED`) **respetan los derechos adquiridos y siguen funcionando** hasta su vencimiento natural.
  - *Modal pre-vuelo:* muestra la **lista individual con checkboxes** de todos los vendibles/combos asociados en `membership_plan_triggers` (aplique 1 a 1 o 1 a N) para que el usuario decida cuáles pausar junto con el plan y cuáles mantener activos.
- **Archivar (`deleted_at`):**
  - **Bloqueador estricto (`canProceed = false`)** si existen **al menos 1 suscripción vigente** (`ACTIVE`, `FROZEN` o `SCHEDULED`) asignada a clientes. El modal informa el bloqueo y ofrece **atajo directo para Pausar el plan** y detener nuevas ventas hasta que venzan todas las membresías activas.
  - Cuando ya no existan suscripciones vigentes, al archivar desactiva automáticamente sus `membership_plan_triggers` (`is_active = false`) y permite elegir cuáles vendibles disparadores pausar.
- **Restaurar:** regresa pausado (`is_active = false`) con sus triggers desactivados para revisión manual.

#### 6.2. Socios / Clientes (`customers`)
- **Pausar / Inactivar (`status = INACTIVE`):**
  - Sigue visible en directorio con filtro Activos/Inactivos, pero **corta toda interacción del sistema** con el socio: fuera de selectores POS/nuevas suscripciones y **el Control de Acceso (Kiosco y Recepción) deniega el ingreso (`CUSTOMER_INACTIVE`)**, cerrando la brecha detectada en `AccessControlServiceImpl`.
  - **Sin `FREEZE` de negocio ni revocación de credenciales:** las tarjetas RFID/QR se conservan vinculadas mientras permanezca inactivo para que una eventual reactivación sea transparente.
- **Archivar (`deleted_at`):**
  - **Modal bloqueante de confirmación** (sin prohibición dura, reservado a roles con `customers:delete`): lista explícitamente todas las suscripciones vigentes del socio (`ACTIVE`, `FROZEN`, `SCHEDULED`) indicando que serán canceladas.
  - **Efectos ACID al confirmar:** (a) marca `deleted_at` / `deleted_by` en `customers`; (b) **cancela (`CANCELLED`)** sus suscripciones vigentes con motivo auditable *"Socio archivado"* y actor; (c) **revoca automáticamente todas sus `access_credentials`** (`is_active = false`, `revoked_at = NOW()`), liberando tarjetas RFID físicas para otro socio; (d) mantiene intactos `orders` y `attendance_logs`.
- **Unicidad de `CI` / `NIT` (`uq_customers_tenant_document`):** índice único parcial **`WHERE deleted_at IS NULL`**. Permite reutilizar un documento tras archivar, pero **bloquea la restauración** desde Papelera si ya existe otro cliente activo con el mismo documento.
- **Restaurar:** regresa en estado `INACTIVE` sin credenciales activas.

#### 6.3. Coaches (`coaches`)
- Alcance mínimo seguro (en espera de reestructuración futura del módulo): separa pausa (`INACTIVE`) de *soft delete* (`deleted_at`), y **bloquea el archivo** si tiene comisiones pendientes de liquidar (`coach_commission_entries.settlement_status = 'PENDING'`), preservando todas las comisiones liquidadas/anuladas (`SETTLED`/`VOIDED`) sin destruir por `CASCADE`.

#### 6.4. Motor Comercial (`pricing_rules` y `promotions`)
- Reemplaza borrado físico en `pricing_rules` e introduce ciclo de vida completo en `promotions` (`deleted_at`, `deleted_by`, `PATCH /status`, `DELETE`).
- El modal advierte si la regla o promoción está **vigente actualmente** (`auto_apply` o dentro de rango fecha/hora); no posee bloqueadores aguas abajo pues las órdenes pasadas preservan snapshot contable. Restauran pausadas (`is_active = false`).

---

### 7. Reglas de Evaluación — Oleada 3 (Estructura, Seguridad y Reportería)

#### 7.1. Sucursales (`branches`) — **Exclusivamente Deshabilitación (Sin Borrado Físico ni Soft Delete)**
- Por el impacto estructural masivo de sus relaciones (`orders`, `cash_shifts`, `branch_stock`, `kardex_movements`, `attendance_logs`), una sucursal **NUNCA admite borrado físico ni `deleted_at`**: solo puede **deshabilitarse (`is_active = false`)**, manteniéndose siempre visible como desactivada en administración y auditoría.
- **Bloqueadores estrictos para deshabilitar:** (1) última sucursal activa del tenant; (2) existencia de turnos de caja `OPEN` o jornadas de servicio abiertas; (3) existencia de suscripciones vigentes exclusivas (`SINGLE_BRANCH`) en esa sucursal.
- **Auditoría en modal:** informa stock físico remanente y lista de usuarios con esa sucursal asignada antes de confirmar; la reactivación re-valida cuota `maxBranches` del plan SaaS.

#### 7.2. Usuarios (`app_users`)
- **Bloqueadores estrictos tanto para Pausar (`DISABLE`) como para Archivar (`DELETE`):**
  1. Auto-pausa o auto-archivo sobre la propia sesión.
  2. Último usuario activo con rol `ADMIN_TENANT`.
  3. Existencia de cualquier **turno de caja abierto (`OPEN`)** a nombre del usuario (**no puede ni desactivarse ni archivarse** hasta cerrar/entregar caja).
- Al confirmar pausa o archivo, revoca automáticamente sesiones y *refresh tokens* activos (`session_refresh_tokens`). Índice único parcial `WHERE deleted_at IS NULL` en `username`/`email`, bloqueando restaurar ante colisión y validando cuota `maxUsers` al reactivar.

#### 7.3. Roles (`roles`) y Plantillas de Impresión (`report_templates`)
- **Roles:** reemplaza borrado físico protegiendo roles de sistema (`is_system = true`) y exigiendo reasignación (`REASSIGN_TO`) hacia otro rol activo cuando existan usuarios asignados. Índice único parcial `WHERE deleted_at IS NULL` en `(tenant_id, code)`.
- **Plantillas de Impresión:** protege plantillas base (`tenant_id IS NULL`) y, si tienen asignaciones en `report_template_assignments`, ofrece revertir al preset base o reasignar a otra plantilla antes de archivar. Índice único parcial `WHERE deleted_at IS NULL` en `(tenant_id, code)`.

---

### 8. Hoja de Ruta Modular (Adopción Progresiva por Oleadas)

Para evitar un cambio monolítico de alto riesgo, la implementación se divide en fases acumulativas:

| Fase / Oleada | Módulos / Entidades | Estado |
| :---: | :--- | :--- |
| **Oleada 1** | **Catálogo, POS e Inventario:** `dishes`, `combos`, `categories`, `ingredients`, `modifier_groups`, `daily_menus`, `inventory_items` + `<app-lifecycle-impact-modal>` + vista temporal Archivados | **Implementada y verificada** (Sprint 10: `TASK-1025`–`TASK-1028`, migración `V48`, `363` `@Test` Backend / `655` tests ERP Frontend) |
| **Transversal 1** | **Papelera Centralizada en Empresa (`/company`) + RBAC granular (`*:delete`, `company:recycle_bin`)** + validación de colisión al restaurar | **Implementada y verificada** (`TASK-1044`, migración `V50`, `371` `@Test` Backend / `676` tests ERP Frontend) |
| **Oleada 2** | **Gimnasio, CRM y Motor Comercial:** `membership_plans`, `customers`, `coaches`, `pricing_rules`, `promotions` + cierre de fuga Kiosco | **Implementada y verificada** (`TASK-1045`, migración `V51`, `382` `@Test` Backend / `679` tests ERP Frontend) |
| **Oleada 3** | **Estructura, Seguridad y Reportería:** `branches` *(solo deshabilitación auditada)*, `app_users`, `roles`, `report_templates` | **Especificada y aprobada** (`TASK-1030` cerrado; construcción en `TASK-1046`, migración `V52`) |

---

## Consecuencias

- **Positivas:** Cero pérdida de integridad referencial en ventas/Kardex/auditoría; UX consistente con un único modal reutilizable; restauración libre de colisiones de SKU; aislamiento modular verificado por `ApplicationModules.verify()`.
- **Trade-offs:** Las consultas JPA de entidades maestras deben filtrar explícitamente `deleted_at IS NULL` (y las consultas históricas/Kardex seguirán pudiendo resolver por ID para mostrar nombres y revertir movimientos).
