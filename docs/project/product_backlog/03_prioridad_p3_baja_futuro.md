---
title: "Product Backlog: Prioridad P3 (Baja Prioridad / Futuro)"
category: "product-backlog"
priority: "P3"
tags:
  - backlog
  - p3
  - low-priority
  - future
  - salon
  - kds
last_updated: "2027-01-02"
status: "active"
---

# 🟢 Product Backlog — Prioridad P3 (Baja Prioridad / Futuro)

> [!NOTE]
> **Definición de Prioridad P3:** Funcionalidades avanzadas, módulos complementarios y extensiones futuras que se abordarán en etapas maduras del producto o ante demanda específica de mercado.  
> **Nota de Absorción:** `PB-055` (*Parametrización de Métodos de Pago Habilitados por Sucursal*) fue absorbido dentro de [`PB-099`](./01_prioridad_p1_alta.md#pb-099) (`TASK-1001`) y `PB-056` (*Gobernanza de Eliminación Lógica*) fue promovido y absorbido por [`PB-105`](./01_prioridad_p1_alta.md#pb-105) (`ADR-0039`) en Sprint 10.  
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P0](./00_prioridad_p0_critica.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P2](./02_prioridad_p2_media.md)

---

## Índice de Hitos P3

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado |
| :--- | :---: | :--- | :--- |
| **PB-125** | `INI-03` | Producto futuro y deuda técnica pendientes al salir a producción | `En Backlog` |
| **PB-009** | `INI-01` | Mapa Visual Interactivo de Distribución de Mesas | `En Backlog` |
| **PB-010** | `INI-01` | Panel KDS Táctil con Métricas de Despacho en Cocina | `En Backlog` |
| **PB-038** | `INI-01` | Módulo de Gestión de Reservas, Capacidad de Salón y Asignación | `En Backlog` |
| **PB-051** | `INI-01` | Integración de Proveedor de Mapas para Selección de Ubicación en Onboarding | `En Backlog` |
| **PB-052** | `INI-01` | Auditoría y Estandarización de Paletas Visuales para Temas Dinámicos | `En Backlog` |
| **PB-054** | `INI-01` | Módulo Avanzado de Encargos Programados (`Scheduled Pickups & Kitchen Queue`) | `En Backlog` |
| **PB-053** | `INI-03` | Desacoplamiento y Extracción del Motor Transversal de Autorizaciones (`core.authorization`) | `En Backlog` |
| **PB-056** | `INI-03` | Gobernanza de Eliminación Lógica (`Soft Deletes`) y Trazabilidad Histórica | `En Backlog` |
| **PB-111** | `INI-02` | Módulo Independiente de Proveedores, Compras y Cuentas por Pagar | `En Backlog` |

---

## Detalle de Hitos P3

<a id="pb-125"></a>
### PB-125 [`INI-03`] [PRODUCTO/PLATAFORMA]: Producto futuro y deuda técnica pendientes al salir
- **Iniciativa:** `INI-03` — Rendimiento, Seguridad y Resiliencia
- **Prioridad:** `P3 - Baja / Futuro` | **Estado:** `En Backlog`
- **Contexto:** nivel P3 del [corte de producción](../sprints/sprint_11_corte_produccion.md). Se analizan cuando se prioricen.
- **Producto** (hitos propios: `PB-117` Wiki, `PB-119` landing, `PB-115` estudios, `PB-107` Telegram, `PB-120` compensaciones):
  - **TASK-1146 [CORE/ARQ] [ANÁLISIS] *(futura)*:** Evaluar qué conceptos suben a nivel de empresa y cuáles quedan por sucursal (disciplinas, entre otros). Mientras tanto, un plan de varias sucursales solo admite disciplinas comunes a todas (decidido el 31/12/2026).
  - **TASK-1113 (`PB-117`):** Tabla filtrable de Parámetros y Configuración en la Wiki.
  - **TASK-1114:** Asistente IA contextual agnóstico sobre la Wiki.
  - **TASK-1106 (`PB-119`, `PB-065`):** Landing Page comercial + SEO técnico para `tecton.work` (`modern-web-guidance-plugin` + Stitch).
  - **TASK-1101 / TASK-1107 / TASK-1108 (`PB-115`):** Los 3 estudios de optimización IA-Humano (compactación de contexto/tokens, escaneo de pruebas módulo por módulo y retrospectiva/estrategia agéntica SDD+ODD).
  - **TASK-1119 / TASK-1120 (`v1.2.0`):** Changelog de novedades para usuario final y notificaciones enriquecidas con botones de acción.
  - **TASK-1109 (`PB-107`, `ADR-0043`):** MVP mensajería operativa con Telegram Bot API.
  - *(Futuro `PB-120`)* Estudio e implementación de `PERIOD_CAP` y expansión completa de `ASSIGNED_CAPACITY` en compensaciones, más revisión evolutiva del esquema de `attendance_logs`.
- **Calidad y plataforma** (`TASK-1102` pertenece a `PB-116`):
  - **TASK-1142 [QA/DEVOPS] *(derivada de `TASK-1123`)*:** Ejecutar las pruebas E2E Playwright dentro del pipeline antes de marcar un `rc` como verificado.
  - **TASK-1143 [DEVSECOPS] *(derivada de `TASK-1123`)*:** Activar análisis de código (CodeQL) y actualizar las dependencias de desarrollo con fallos críticos o altos en ambos frontends.
  - **TASK-1129 [ARQ/HEXAGONAL] [BACKEND] *(Sprint 12+; el código nuevo ya se rige por la regla general de `TASK-1133`)*:** Auditar y adoptar progresivamente **Arquitectura Hexagonal estricta** (`domain/` puro Java sin JPA/Spring Web + `application/` + `infrastructure/` + reglas ArchUnit) en el resto de módulos backend tomando como plantilla de referencia `modules.compensation` (`TASK-1125`).
  - **TASK-1022:** Bucket/storage para distribución automática de `tecton-kiosk-bridge`.
  - **TASK-1063:** Migrar `nginxinc/nginx-unprivileged` → `nginx/nginx-unprivileged` y limpiar `.trivyignore`.
  - **BUG-1101:** Revisar `REPORTS_CENTER` por defecto en plantilla vertical `GYM`.
  - **TASK-1102 (`PB-116`):** Análisis técnico de capacidades nativas de PostgreSQL 19.
  - Sin decidir, vulnerabilidades restantes (baja a media): imagen propia de Caddy compilada con Go corregido, o repetir el escaneo cuando salga una nueva. Workaround: conservar la imagen oficial.
- **Observaciones técnicas sin tarea:**
  - Una prueba de validación de stock falló una vez sin repetirse.
  - No se midió el costo del tope de cupo en listas grandes.
  - La aplicación pesa más que el límite configurado (930 kB sobre 500 kB).
  - Revisar los datos de prueba locales (`local_data/test-data/`) tras las migraciones `V68`–`V74`, como pide la gobernanza de testing.

---

<a id="pb-009"></a>
### PB-009 [`INI-01`] [SALON/UI]: Mapa Visual Interactivo de Distribución de Mesas
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Editor interactivo drag & drop para diagramar salones y terrazas, con visualización gráfica del estado de mesas en tiempo real.

---

<a id="pb-010"></a>
### PB-010 [`INI-01`] [POS/KDS]: Panel KDS Táctil con Métricas de Despacho en Cocina
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Pantalla táctil interactiva para cocina/preparación con cronómetros por orden y métricas de tiempos de despacho.

---

<a id="pb-038"></a>
### PB-038 [`INI-01`] [SALON]: Módulo de Gestión de Reservas, Capacidad de Salón y Asignación de Mesas
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Agenda de reservas por fecha, turno y sucursal, asignación de mesas/sillas con control de capacidad máxima y estados (`PENDIENTE`, `CONFIRMADA`, `CLIENTE_SENTADO`, `CANCELADA`, `NO_SHOW`).

---

<a id="pb-051"></a>
### PB-051 [`INI-01`] [ONBOARDING/GIS]: Integración de Proveedor de Mapas para Selección de Ubicación en Onboarding
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Selector de coordenadas geográficas (`latitude`, `longitude`) con geocodificación inversa (Leaflet/OSM) preservando ingreso manual offline.

---

<a id="pb-052"></a>
### PB-052 [`INI-01`] [THEME/A11Y]: Auditoría y Estandarización de Paletas Visuales para Temas Dinámicos
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Auditoría WCAG AA (`>= 4.5:1`) en todas las variantes de color y modos Claro/Oscuro del Design System.

---

<a id="pb-054"></a>
### PB-054 [`INI-01`] [POS/OPERACIONES]: Módulo Avanzado de Encargos Programados (`Scheduled Pickups`)
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Agenda cronológica de entregas (`pickup_scheduled_time` en `TIMESTAMPTZ`), alertas previas y gestión de señas parciales.

---

<a id="pb-053"></a>
### PB-053 [`INI-03`] [CORE/ARQ]: Extracción del Motor Transversal de Autorizaciones (`core.authorization`)
- **Iniciativa:** `INI-03` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Extraer `AuthorizationRequest` desde `modules.finance` hacia un módulo transversal para soportar autorizaciones en compras masivas, mermas extraordinarias o RRHH sin depender de `cash_shift_id`, pasando `ApplicationModules.verify()`.

---

<a id="pb-056"></a>
### PB-056 [`INI-03`] [CORE/DATOS]: Gobernanza de Eliminación Lógica (`Soft Deletes`) y Trazabilidad Histórica
- **Estado:** `Promovido y absorbido por PB-105 (P1 — Sprint 10)` → Ver [`01_prioridad_p1_alta.md#pb-105`](./01_prioridad_p1_alta.md#pb-105) y [`ADR-0039`](../../adr/0039_entity_lifecycle_soft_delete_and_dependency_impact.md).

---

<a id="pb-111"></a>
### PB-111 [`INI-02`] [PURCHASING/SUPPLIERS/ACCOUNTING]: Módulo Independiente de Proveedores, Compras y Cuentas por Pagar
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P3 - Baja / Futuro` | **Estado:** `En Backlog`
- **Contexto:** Separado explícitamente de `Personal y Colaboradores` (`PB-109`, [`ADR-0041`](../../adr/0041_staff_scheduling_and_operational_compensation.md)) para evitar mezclar cuentas contables de proveedores de productos/servicios corporativos con compensaciones operativas de personal.
- **Alcance:** Catálogo multi-rubro de proveedores, órdenes/facturas de compra ligadas a lotes de inventario (`PB-100`), servicios recurrentes de terceros, gastos corporativos y cuentas por pagar preparadas para futura integración contable.

---

<a id="pb-112"></a>
### PB-112 [`INI-03`] [AUTOMATION/CORE/MULTI-MODULE]: Motor Genérico de Automatización por Eventos (`ECA: Evento → Condición → Acción`)
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P3 - Baja / Futuro` | **Estado:** `En Backlog`
- **Contexto:** Actualmente la asignación automática en el alta de cliente funciona mediante `subscription_plan_triggers` (`trigger_source = 'CUSTOMER_ONBOARDING'`), suficiente para el MVP. Sin embargo, para escalar reglas de negocio configurables por empresa sin quemar condiciones ni acoplar módulos en código Java, se plantea un motor transversal `modules.automation`.
- **Arquitectura Propuesta:**
  - Tabla declarativa `automation_rules` (`tenant_id`, `branch_id`, `trigger_event`, `conditions_json`, `action_type`, `action_payload_json`, `priority`, `is_active`).
  - **Sin reescribir listeners actuales:** los listeners estructurales existentes (`InventoryEventListener`, `SubscriptionEventListener`, `AccessLiveStreamService`, `BackofficeTelemetryListener`, `TenantAuditEventListener`) se mantienen intactos garantizando invariantes ACID/Kardex/SSE/Auditoría; el motor ECA se suscribe **en paralelo** a los eventos de dominio `.api` y despacha a `Map<ActionType, RuleActionHandler>` (Strategy).
  - Separación clara respecto a `SystemParameter` (interruptores técnicos/operativos vs reglas de negocio por evento).
- **Casos de Uso Objetivo Multi-Módulo:**
  1. *Gimnasio / CRM:* prueba gratuita única anti-abuso validando historial previo por CI/documento en `CUSTOMER_CREATED`.
  2. *Suscripciones:* flujo de retención/cortesía temporal al dispararse `SUBSCRIPTION_EXPIRED` o racha de inactividad.
  3. *POS / Restaurante y Gimnasio:* generación automática de cupón, puntos o cortesía en `ORDER_PAID` por monto mínimo o cumpleaños.
  4. *Inventario:* alerta al responsable o borrador de reposición ante `STOCK_BELOW_MINIMUM` o lote próximo a vencer.
  5. *Personal y Horarios:* ajuste/bono automático sugerido en liquidación al superar metas de asistencia válida o puntualidad sin ausencias.
