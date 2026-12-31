# Sprint 11 — Clasificación UAT Cliente & Especificación SDD Congelada `PB-122` (`TASK-1127`)

> **Estado:** `CONSOLIDADO — TASK-1127 CERRADA (BUG-1104, 1106, 1107, 1108 Y TASK-1126 IMPLEMENTADAS; TASK-1128 PARCIAL (GRUPO 1); PENDIENTES BUG-1105, BUG-1109 Y GRUPO 2)`  
> **Requisito Obligatorio de UX (Google Stitch):** Antes de codificar la interfaz de **`TASK-1128`** (selector/gestión de almacenes, pestaña unificada de Autorizaciones en `/cash-control` con extracción Almacén → Mostrador y flujo guiado de Cuadre de Mostrador por Turno), el agente ejecutor **DEBE prototipar y validar las pantallas en Google Stitch** usando etiquetas 100% en español.

> **Rediseño en curso (`TASK-1134`):** [sprint_11_shift_and_counter_reconciliation_design.md](./sprint_11_shift_and_counter_reconciliation_design.md) propone reemplazar las secciones 2.1 a 2.3 y sus prototipos. No construir desde aquí hasta que se confirme.

---

## 1. Clasificación Deduplicada de Bugs y Observaciones UAT (Causas Raíz Verificadas en Código)

| ID | Severidad | Tipo | Hallazgo Consolidado | Causa Raíz Verificada en el Código Actual | Solución Técnica Acotada |
| :--- | :---: | :---: | :--- | :--- | :--- |
| **`BUG-1104`** | 🔴 **P0** | **Bug Crítico Integridad Financiera** | **Autorizaciones pendientes no bloquean cierre de caja ni cierre de jornada + falta aprobación por PIN inline en gastos** *(unifica 2 notas duplicadas del levantamiento)* | 1. `CashShiftService.java` **no inyecta `ShiftAuthorizationRepository`**: `closeShift()` y el cierre de jornada (`closeServiceSession`) jamás verifican autorizaciones en estado `PENDING`.<br>2. Aunque `ShiftAuthorizationService.validateSupervisorPin()` ya existe en backend, el flujo de gastos menores en `cash-control` no ofrece el botón *"Aprobar con PIN de supervisor"* sin cerrar sesión del cajero. | 1. Bloquear `closeShift()` si existen `ShiftAuthorization` `PENDING` para ese `cashShiftId` (`BusinessRuleException` con conteo y detalle).<br>2. Bloquear cierre de jornada si existen `PENDING` en la sucursal/jornada.<br>3. Habilitar aprobación inmediata por **PIN de supervisor** inline en el flujo de gastos y cola de autorizaciones sin salir de la sesión del cajero. |
| **`BUG-1105`** | 🟠 **P1** | **Bug UX / Lógica** | **Evaluación de pagos muestra todas las disciplinas en el dropdown** aunque el coach solo tenga asignada 1 | `staff.component.html` L612 itera `@for (d of disciplines(); ...)` mostrando el catálogo global del tenant en lugar de filtrar por las disciplinas donde el colaborador evaluado tiene turnos/políticas asignadas. | Calcular `computed()` `availableEvalDisciplines()` cruzando las disciplinas presentes en los turnos del período evaluado + asignaciones de política del colaborador seleccionado (auto-seleccionando/limpiando si cambia de coach). |
| **`BUG-1106`** | 🟠 **P1** | **Bug UX / Z-Index** | **Emoji Picker queda oculto detrás del drawer** al crear/editar una categoría | `<app-emoji-picker>` renderiza su popover con posicionamiento relativo/absoluto dentro del `<app-drawer>` en `catalog.component.html` L1826, quedando recortado/debajo del stacking context del drawer. | Aplicar exactamente el mismo patrón certificado en `BUG-1103` (`<app-column-picker>`) y `TASK-1016` (`<app-searchable-select>`): popover `position: fixed` (`z-[9999]`) calculado con `getBoundingClientRect()` + clamp/flip en viewport y cierre con `Escape`/scroll. |
| **`BUG-1107`** | 🟠 **P1** | **Bug UX / Deuda DRY** | **Apertura de turno en POS aún pregunta Menú del Día** y usa componente distinto al de Control de Caja | `PosComponent` mantiene su propio modal inline de apertura que todavía solicita `dailyMenu`/`menuId`, mientras `CashControlComponent` abre turno sin pedir menú (`openShift({ branchId, initialCash })`). Son 2 UIs distintas para la misma acción. | Extraer **un único primitivo reutilizable** `<app-open-shift-drawer>` (o modal crítico DS3) sin selector de menú del día (responsabilidad exclusiva de Jornada del Admin) e integrarlo en `/pos` y `/cash-control`. |
| **`BUG-1108`** | 🟠 **P1** | **Bug Visual / DS3** | **Empresa → Usuarios fuera de Design System v3 + error `z-index` + auditoría de modales** | `users.component.html` L217 y `roles.component.html` L324 usan overlays manuales `<div class="fixed inset-0 z-50 ...">` fuera de DS3; además `catalog.component.html` L1985/2025/2043 tiene `fixed inset-0 z-[100]` crudos y existen `13` usos de `<app-modal>` en `cash-control`, `finance`, `daily-menus`, `staff` y `reporting-templates`. | Migrar formularios de `UsersComponent` y `RolesComponent` a `<app-drawer pageDrawer>` DS3 con `z-index` correcto y auditar cada `<app-modal>` / overlay crudo dejando modales **solo** para decisiones críticas (cierre ciego, archivo, pago/anulación) y pasando formularios a `<app-drawer>`. |
| **`BUG-1109`** | 🟠 **P1** | **Bug Lógica Calendario** | **Badge `SOLAPAMIENTO` falso positivo** cuando disciplinas/salones son distintos | `ScheduleCalendarProjector.java` L169–191 marca `hasOverlap = true` ante cualquier par de turnos con horas cruzadas en la misma sucursal, sin verificar si comparten coach ni salón. | Restringir `hasOverlap` a conflictos reales: **mismo colaborador (`assignedStaffId`)** o **mismo salón (`spaceId`)**, exponiendo `overlapReason` legible (`COACH_CONFLICT` / `SPACE_CONFLICT`). |
| **`TASK-1126`** | 🟠 **P1** | **Feature RBAC / UX Cajero** | **Cajero no puede ver su histórico de cierres de caja** | `FinanceController.getShiftsHistory()` ya acepta `finance:shifts`, pero `/finance` está restringido a supervisores/admin y `/cash-control` no tiene vista de cierres históricos. Además `getShiftsHistory()` acepta `cashierId` libre en query param (riesgo de ver turnos ajenos si se abre). | 1. **Seguridad Backend (Anti-IDOR):** Si el usuario tiene `finance:shifts` pero NO `finance:shifts_supervisor`/`finance:reports`/Admin, forzar `cashierId = currentUserId()` y soportar paginación real.<br>2. **UX sin abrir `/finance`:** Agregar pestaña **"Mis Turnos"** con `<app-table-pagination>` y detalle de cierre propio dentro de `/cash-control`. |

---

## 2. Especificación SDD Congelada `PB-122` (`TASK-1127` → Build `TASK-1128`)

### Decisiones Congeladas con el Product Owner
1. **Modelo de Almacenes ($N$ por sucursal):** Tabla genérica `inventory_warehouses` que soporta **$N$ almacenes** por sucursal (`warehouse_type`: `STORAGE` | `COUNTER`), con **seed automático por sucursal** de **`Mostrador Principal`** (`COUNTER`, `is_default_sales_point = true`) y **`Almacén Principal`** (`STORAGE`).
2. **Migración Cero-Downtime para Producción (`tecton.work`):** Al aplicar la migración Flyway, **el 100% del stock y lotes existentes** (`branch_stock`, `inventory_lots`) queda asignado inicialmente al **`Mostrador Principal` (`COUNTER`)** de cada sucursal para no interrumpir ninguna venta en curso; posteriormente el administrador traslada excedentes al **`Almacén Principal` (`STORAGE`)**.
3. **Cuadre Físico de Mostrador al Cerrar Caja (Configurable):** Invitación guiada opcional por defecto tras cerrar la caja + parámetro booleano por sucursal **`inventory.require_counter_count_on_shift_close`** (default `false`) para empresas que deseen volverlo obligatorio antes de finalizar el cierre de turno.

---

### 2.1 Cadena de Verdad Única (Almacén → Mostrador → Catálogo → Lista de Ventas → POS)

```mermaid
flowchart LR
    subgraph INV["modules.inventory (Fuente de Verdad Física)"]
        W1["📦 Almacén Principal<br/>(STORAGE · 1..N almacenes)"]
        W2["🏪 Mostrador Principal<br/>(COUNTER · is_default_sales_point = true)"]
        W1 -- "1. Reposición de Jornada (Admin)<br/>2. Extracción Excepcional (Cajero + Autorización)" --> W2
    end

    subgraph CAT["modules.catalog (Capa Comercial)"]
        D["Catálogo de Vendibles<br/>Lee stock disponible de Mostrador (COUNTER)"]
        DM["Lista de Ventas (DailyMenu)<br/>Opcional: cupo diario <= stock COUNTER<br/>+ precios específicos de jornada"]
        D --> DM
    end

    POS["💳 POS (Venta)<br/>Descuenta de Mostrador (COUNTER)<br/>y registra warehouse_id + cash_shift_id en Kardex"]

    W2 --> D
    DM --> POS
```

- **Rubros CON inventario (`TRACKED_INVENTORY`):** `Almacén (STORAGE)` $\rightarrow$ `Mostrador (COUNTER)` $\rightarrow$ `Catálogo` $\rightarrow$ `Lista de Ventas` $\rightarrow$ `POS`.
- **Rubros SIN inventario (`COMMERCIAL_NO_INVENTORY`):** 0 impacto; Catálogo y Lista de Ventas permanecen 100% independientes.

### 2.2 Modelo ER de Almacenes y Cuadre por Turno

```mermaid
erDiagram
    inventory_warehouses ||--o{ branch_stock : "stock por almacén"
    inventory_warehouses ||--o{ inventory_lots : "lotes ubicados en almacén"
    inventory_warehouses ||--o{ kardex_movements : "traza origen/destino"
    inventory_warehouses ||--o{ inventory_count_sessions : "conteo físico por almacén"

    inventory_warehouses {
        uuid id PK
        uuid tenant_id
        uuid branch_id
        varchar code "Ej. MOSTRADOR-01, ALMACEN-01"
        varchar name "Mostrador Principal, Almacén Principal, etc."
        varchar warehouse_type "COUNTER | STORAGE"
        boolean is_default_sales_point "Máx. 1 activo true por sucursal"
        boolean is_active
        timestamptz deleted_at
    }

    branch_stock {
        uuid id PK
        uuid branch_id
        uuid warehouse_id FK "NOT NULL (migrado a COUNTER default)"
        uuid inventory_item_id FK
        numeric current_quantity
    }

    kardex_movements {
        uuid id PK
        uuid branch_id
        uuid warehouse_id FK "NOT NULL"
        uuid cash_shift_id "Nullable UUID lógico (sin FK cross-module)"
        uuid authorization_id "Nullable UUID lógico si vino de extracción autorizada"
        varchar movement_type "TRANSFER_OUT | TRANSFER_IN | SALE | COUNT_ADJUST | ..."
    }

    inventory_count_sessions {
        uuid id PK
        uuid branch_id
        uuid warehouse_id FK "NOT NULL"
        uuid cash_shift_id "Nullable UUID lógico del turno"
        varchar count_purpose "GENERAL | SHIFT_OPENING_CHECK | SHIFT_HANDOVER"
    }
```

> **Integridad Spring Modulith (Cero Ciclos):** `modules.inventory` guarda `cash_shift_id` y `authorization_id` como UUIDs lógicos sin FK cross-module ni dependencias hacia `modules.finance`.

### 2.3 Motor Unificado de Autorizaciones (`Strategy/Handler` + Eventos Modulith)

```mermaid
flowchart TD
    UI["Pestaña Unificada: Autorizaciones en /cash-control<br/>(Gasto Menor | Anulación de Venta | Extracción Almacén → Mostrador)"]
    AUTH["ShiftAuthorizationService (modules.finance)<br/>Ciclo: PENDING → APPROVED / REJECTED<br/>Canales: Solicitud Remota O PIN Supervisor Inline<br/>Bloquea closeShift() y closeBusinessDay() si PENDING"]
    H1["ExpenseAuthHandler<br/>(Registra/aprueba gasto de caja menor)"]
    H2["OrderCancellationAuthHandler<br/>(Habilita/ejecuta anulación POS)"]
    H3["WarehouseExtractionAuthHandler<br/>(Publica AuthorizationApprovedEvent con payload JSON:<br/>itemId, qty, sourceWarehouseId, targetWarehouseId, cashShiftId)<br/>→ modules.inventory ejecuta transferencia atómica STORAGE → COUNTER"]

    UI --> AUTH
    AUTH -- "EXPENSE" --> H1
    AUTH -- "ORDER_CANCELLATION" --> H2
    AUTH -- "WAREHOUSE_EXTRACTION" --> H3
```

- **Pestaña unificada en `/cash-control`:** Consolida todas las solicitudes del cajero en **Autorizaciones** (con payload tipado en `shift_authorizations.payload_json` JSONB), ofreciendo siempre **ambos canales**: *Enviar solicitud remota* o *Autorizar ahora con PIN de supervisor*.
- **Flujo de Cuadre de Turno del Cajero:**
  1. **Al iniciar turno:** Acceso rápido *"Ver stock inicial de mostrador"* para verificar recepción física.
  2. **Al cerrar caja:** Tras confirmar el arqueo de dinero, si la sucursal usa inventario:
     - Con `inventory.require_counter_count_on_shift_close = false` *(default)*: muestra tarjeta/CTA guiado **"Realizar cuadre físico de mostrador"** hacia `/inventory?tab=counts&warehouse=<COUNTER>&shiftId=<ID>` (reutilizando `inventory_count_sessions` con `count_purpose = SHIFT_HANDOVER`).
     - Con `inventory.require_counter_count_on_shift_close = true`: exige completar el conteo `SHIFT_HANDOVER` del turno antes de sellar el cierre definitivo de caja.
  3. **Reporte / Acta de Entrega de Turno:** Muestra *Stock Inicial del Turno + Reposiciones/Extracciones − Ventas del Turno = Stock Esperado vs. Conteo Físico = Diferencia*, imprimible para entrega al siguiente cajero y auditoría del administrador.

#### Reparto de construcción de `TASK-1128` por grupos (decisión 2026-12-31)

| Parte | Grupo | Estado |
| :--- | :---: | :--- |
| Motor de handlers, `AuthorizationApprovedEvent`, `payload_json`, PIN inline, bloqueo de cierre de turno y jornada (`V63`) | 1 | ✅ Construido |
| Pestaña Autorizaciones con PIN para cualquier tipo | 1 | ✅ Construido |
| `WarehouseExtractionAuthHandler` y formulario de extracción (requiere `inventory_warehouses`) | 2 | Pendiente. Hasta registrar su handler, el backend rechaza `WAREHOUSE_EXTRACTION` |
| Cuadre de mostrador al cerrar y parámetro `inventory.require_counter_count_on_shift_close` | 2 | Pendiente. `finance` no puede depender de `inventory` (ciclo): la exigencia entra por un puerto que expone `finance` e implementa `inventory` |

**Prototipos Stitch** (proyecto `12846191429763141458`): Autorizaciones con PIN y extracción (`b3c246bdfc0d44adb8fd72900756eee5`), Cierre y entrega de turno en 3 pasos (`5c3578e03ab14e988df6042dd38d2733`) y Mis Turnos con apertura (`10fb542cdc1e4e07be8542fde14e9680`). *Pendientes de validación del usuario antes de construir extracción y cuadre.*

### 2.4 Glosario SSOT en Español para UI (`TASK-1128` — Cero Enums en Inglés)

| Código Interno | Etiqueta Obligatoria en UI |
| :--- | :--- |
| `COUNTER` | **Mostrador (Punto de Venta)** |
| `STORAGE` | **Almacén** |
| `WAREHOUSE_EXTRACTION` | **Extracción de Almacén a Mostrador** |
| `SHIFT_HANDOVER` | **Cuadre de entrega de turno** |
| `SHIFT_OPENING_CHECK` | **Verificación de apertura de turno** |
| `TRANSFER_OUT` / `TRANSFER_IN` | **Traslado entre almacenes (Salida / Entrada)** |
