# Sprint 11 — Clasificación de Hallazgos UAT Cliente & Análisis Arquitectónico de Almacenes/Autorizaciones

> **Propósito:** Consolidar, deduplicar y priorizar todos los bugs y observaciones levantados en la 1.ª capacitación con el cliente de gimnasio, junto con el análisis Fase 1–2 de **Almacenes (Almacén vs. Mostrador), Cuadre de Inventario por Turno y Motor Unificado de Autorizaciones (`TASK-1127` / `PB-122`)**.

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

## 2. Análisis Arquitectónico Fase 1–2 (`TASK-1127` / `PB-122`): Almacenes, Cuadre de Inventario por Turno y Motor Unificado de Autorizaciones

> *Este bloque abarca los 3 hallazgos estructurales interconectados de Inventario y Caja. Se presenta como propuesta Fase 1–2 para validar contigo antes de construir `TASK-1128`.*

### 2.1 Concepto de Almacenes (`STORAGE` Almacén vs. `COUNTER` Mostrador) y Cadena de Verdad Única

Tu razonamiento es arquitectónicamente exacto: **Mostrador (`COUNTER`) no es la Lista de Ventas; es una ubicación física/almacén especial dentro de `modules.inventory`**.

```mermaid
flowchart LR
    subgraph INV["modules.inventory (Fuente de Verdad Física)"]
        W1["📦 Almacén Principal<br/>(type: STORAGE)"]
        W2["🏪 Mostrador / Punto de Venta<br/>(type: COUNTER, is_sales_point = true)"]
        W1 -- "1. Reposición de Jornada (Admin)<br/>2. Extracción Excepcional (Cajero + Autorización)" --> W2
    end

    subgraph CAT["modules.catalog (Capa Comercial)"]
        D["Catálogo de Vendibles<br/>Lee stock disponible de COUNTER"]
        DM["Lista de Ventas (DailyMenu)<br/>Opcional: cupo diario <= stock COUNTER<br/>+ precios específicos de jornada"]
        D --> DM
    end

    POS["💳 POS (Venta)<br/>Descuenta de COUNTER<br/>(y registra cash_shift_id en Kardex)"]

    W2 --> D
    DM --> POS
```

- **Regla de Oro para Usuarios CON vs. SIN Inventario:**
  - **Con inventario (`TRACKED_INVENTORY`):** `Almacén (STORAGE)` $\rightarrow$ `Mostrador (COUNTER)` $\rightarrow$ `Catálogo` (disponibilidad física real = stock en `COUNTER`) $\rightarrow$ `Lista de Ventas` (puede poner un cupo menor o precio especial, nunca vender más de lo que hay en `COUNTER` si `allow_negative_stock = false`) $\rightarrow$ `POS` (descuenta de `COUNTER`).
  - **Sin inventario (`COMMERCIAL_NO_INVENTORY`):** 0 impacto; Catálogo y Lista de Ventas siguen 100% independientes como hoy.
- **Migración Cero-Fricción (Retrocompatibilidad):**
  - Nueva tabla `inventory_warehouses` (`id`, `tenant_id`, `branch_id`, `code`, `name`, `warehouse_type`: `STORAGE` | `COUNTER`, `is_default_sales_point`, `is_active`, `deleted_at`).
  - Por cada sucursal existente, la migración crea automáticamente **`Mostrador Principal` (`COUNTER`, default)** (asignándole todo el `branch_stock` / `inventory_lots` existentes para que ningún tenant actual pierda stock vendible al actualizar!) y **`Almacén Principal` (`STORAGE`)** opcional/activable por parámetro o directamente visible en `/inventory`.
  - Esto además deja resuelta la base de datos para `PB-033` (Almacén Central vs Sucursal) y `PB-004` (Transferencias entre Sucursales)!

### 2.2 Motor Unificado de Autorizaciones con Patrón Strategy/Handler (`modules.finance` + Eventos Modulith)

Separamos **"la autorización (ciclo de vida, PIN, auditoría, bloqueo de cierre)"** de **"la acción de negocio que dispara al aprobarse"**:

```mermaid
flowchart TD
    UI["Tab Unificada: Autorizaciones en /cash-control<br/>(Solicitar: Gasto Menor | Anulación Venta | Extracción Almacén → Mostrador)"]
    AUTH["ShiftAuthorizationService (modules.finance)<br/>Ciclo: PENDING → APPROVED / REJECTED<br/>Canales: Remoto O PIN Supervisor Inline<br/>Bloquea closeShift() y closeBusinessDay() si PENDING"]
    H1["ExpenseAuthHandler<br/>(Crea/aprueba gasto en caja menor)"]
    H2["OrderCancellationAuthHandler<br/>(Habilita/ejecuta anulación POS)"]
    H3["WarehouseExtractionAuthHandler<br/>(Publica AuthorizationApprovedEvent<br/>→ modules.inventory ejecuta transferencia<br/>STORAGE -qty → COUNTER +qty con cashShiftId)"]

    UI --> AUTH
    AUTH -- "EXPENSE" --> H1
    AUTH -- "ORDER_CANCELLATION" --> H2
    AUTH -- "WAREHOUSE_EXTRACTION" --> H3
```

- **Beneficio UX en `/cash-control`:** En lugar de tener flujos dispersos entre *Gastos* y *Autorizaciones*, la pestaña **Autorizaciones** concentra **todas las solicitudes del turno** con un selector claro del tipo (*Gasto de caja menor*, *Anulación de venta*, *Extracción de almacén a mostrador*) y en **todas** ofrece ambos canales: **Enviar a supervisor** o **Autorizar ahora con PIN**.
- **Trazabilidad en Kardex:** `kardex_movements` añade columnas opcionales `warehouse_id` y `cash_shift_id` (nullable, sin acoplar FK entre módulos — referencia por UUID siguiendo Spring Modulith). Así cada movimiento de mostrador sabe exactamente a qué turno de cajero pertenece.

### 2.3 Cuadre / Cierre de Inventario del Turno de Cajero (Inicio + Cierre sin Duplicar Módulos)

- **No se crea un "segundo módulo de turnos"**, sino que se enlaza el turno de caja existente (`cash_shift_id`) con el motor ya construido de **`inventory_count_sessions` (`PB-100`)**:
  1. **Al iniciar turno (Verificación de Apertura de Mostrador — opcional/rápida):** En `/cash-control`, acceso directo **"Ver stock inicial de mostrador"** (o resumen de artículos en `COUNTER`) para que el cajero confirme con qué existencias recibe el mostrador.
  2. **Al cerrar caja (Flujo guiado post-arqueo):** Al completar el cierre de dinero en `/cash-control`, el modal/banner de confirmación invita al cajero con un CTA destacado: **"Hacer cuadre de inventario de mostrador"** (parametrable si la sucursal usa inventario), llevándolo directo a `/inventory?tab=counts&warehouse=COUNTER&shiftId=...` (o vista compacta de conteo filtrada al Mostrador).
  3. **Conteo y Acta de Entrega (`count_purpose = SHIFT_HANDOVER`, `cash_shift_id`, `warehouse_id`):**
     - Muestra el **Stock Inicial del Turno** + **Reposiciones/Extracciones recibidas** − **Ventas del Turno** = **Stock Esperado en Mostrador** vs. **Conteo Físico del Cajero** = **Diferencia**.
     - Al confirmar, genera el ajuste/evidencia inmutable ligada al turno y un **Resumen/Acta imprimible de Entrega de Turno** para el siguiente cajero y auditoría del administrador.

### 3 Preguntas Rápidas para Congelar `TASK-1127` (cuando pasemos a este bloque)
1. **Alcance de Almacenes en v1:** ¿Arrancamos con **2 ubicaciones fijas por sucursal** (*Almacén Principal* + *Mostrador*) o permitimos crear **N almacenes libres** desde el día 1 (marcando 1 como *Mostrador / Punto de Venta*)? *(Recomendación: tabla genérica `inventory_warehouses` que soporta N, con seed por defecto de Mostrador + Almacén).*
2. **Obligatoriedad del Cuadre de Inventario al Cerrar Caja:** ¿El cuadre físico de mostrador al cerrar caja debe ser **invitación guiada opcional** (recomendado para no trabar cierres) o **bloqueante por parámetro** (`inventory.require_counter_count_on_shift_close`, default `false`)?
3. **Almacén vs. Mostrador en el Cliente Actual:** Al migrar la BD de producción (`tecton.work`), ¿todo el stock actual debe quedar inicialmente en **Mostrador (`COUNTER`)** para no interrumpir las ventas en vivo, y luego el admin mueve el excedente a **Almacén (`STORAGE`)**? *(Recomendación: Sí, 100% seguro sin downtime).*
