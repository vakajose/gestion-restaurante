---
title: "Product Backlog Vivo: Prioridad P1 (Alta Prioridad)"
category: "product-backlog"
priority: "P1"
tags:
  - backlog
  - p1
  - high-priority
  - sprint-10
last_updated: "2026-12-10"
status: "active"
---

# 🟠 Product Backlog Vivo — Prioridad P1 (Alta Prioridad)

> [!NOTE]
> **Definición de Prioridad P1:** Hitos/Features críticos para la expansión comercial, robustez de infraestructura y madurez operativa multi-rubro.  
> **Histórico Archivado:** Todos los ítems P1 completados en Sprints 2–9 (`PB-049`, `PB-061`–`PB-063`, `PB-070`–`PB-075`, `PB-077`–`PB-079`, `PB-083`, `PB-085`–`PB-089`, `PB-091`–`PB-096`) residen cerrados en [`docs/project/sprints/README.md`](../sprints/README.md).  
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P0](./00_prioridad_p0_critica.md) | [Prioridad P2](./02_prioridad_p2_media.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Hitos P1 Pendientes

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado | Planificación |
| :--- | :---: | :--- | :--- | :--- |
| **PB-099** | `INI-01` | Evolución Gimnasio v2 y POS Multi-Pago (Pago Mixto, Voz en Accesos, Pase Diario y Teclado Independiente) | `En Análisis` | **Sprint 10 (Hilo B)** |
| **PB-104** | `INI-01` | Gestión de Coaches / Colaboradores *(evolucionado hacia `PB-109` + `PB-110`)* | `Reemplazado por PB-109/PB-110` | **Sprint 10 (`ADR-0041`)** |
| **PB-109** | `INI-01` | Personal Multi-Vertical, Coberturas y Compensación Operativa Desacoplada *(Etapa 1 completada / Etapa 2 especificada)* | `Etapa 1 Completada` | **Sprint 10 (`ADR-0041`, `V55`)** |
| **PB-110** | `INI-01` | Horarios, Turnos, Disciplinas, Salones y Cómputo Deduplicado de Asistencias *(Etapa 1 completada / Etapa 2 especificada)* | `Etapa 1 Completada` | **Sprint 10 (`ADR-0041`, `V55`)** |
| **PB-103** | `INI-04` | Centro de Reportería Interactiva Screen-First (Gráficos, Tablas e Impresión bajo Demanda) | `En Análisis` | **Sprint 10 (Hilo B)** |
| **PB-108** | `INI-01` | Rediseño de Navegación: Hub `⊞ Aplicaciones`, Sidebar Configurable de 1 Nivel y Empresa por Pestañas | `Especificado y Aprobado` | **Sprint 10 (Hilo B — previo a `PB-102`)** |
| **PB-101** | `INI-03` | Auditoría de Rendimiento, Pruebas de Estrés, Dimensionamiento de Capacidad y Postura de Seguridad | `Especificado y Aprobado` | **Sprint 10 (Hilo A)** |
| **PB-102** | `INI-03` | Caché de Menús Dinámicos y Permisos/Programas Efectivos por Tenant y Rubro | `Especificado y Aprobado` | **Sprint 10 (Hilo A — tras `PB-108`)** |
| **PB-100** | `INI-02` | Redefinición Integral del Módulo de Inventario Independiente (Genérico e Integrado al POS) | `En Análisis` | **Sprint 10 (Hilo C: Spec) → Sprint 11 (Build)** |
| **PB-105** | `INI-03` | Gobernanza Transversal de Ciclo de Vida, Soft Delete (`deleted_at`), Impacto en Dependencias y Papelera Centralizada *(absorbe `PB-056`)* | `Oleada 1 Cerrada · Oleadas 2–3 Especificadas` | **Sprint 10 (Hilo D: Oleada 1 + Papelera/RBAC + Oleadas 2–3)** |
| **PB-107** | `INI-05` | Integración de Mensajería Operativa con Telegram Bot API (Canal Desacoplado para Alertas y Dueños) | `Spec Aprobada` | **Sprint 10 (Fase 1–2 `ADR-0043`) · Build en Sprint 11** |
| **PB-004** | `INI-02` | Transferencias de Stock entre Sucursales (`StockTransfer`) | `En Backlog` | Post-`PB-100` |
| **PB-033** | `INI-02` | Modelo de Inventario Parametrizable (Almacén General Centralizado vs Sucursal) | `En Backlog` | Post-`PB-100` |
| **PB-024** | `INI-04` | Panel de Analítica, Métricas de Negocio y Rentabilidad Neta (`modules.analytics`) | `En Backlog` | Post-`PB-100` |
| **PB-005** | `INI-04` | Consolidación Financiera y Reportería Multi-Sucursal | `En Backlog` | Futuro |
| **PB-116** | `INI-03` | Análisis de Explotación de Capacidades Nativas de PostgreSQL 19 | `En Backlog` | **Sprint 11+ (Post-Go-Live)** |

---

## Detalle de Hitos P1 Pendientes

<a id="pb-099"></a>
### PB-099 [`INI-01`] [GYM/POS/ACCESO]: Evolución Gimnasio v2 y POS Multi-Pago (Pago Mixto, Voz, Pase Diario y Teclado Independiente)
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P1 - Alta (Sprint 10 — Hilo B)`
- **Estado:** `En Análisis y Co-Diseño`
- **Contexto:** Observaciones operativas directas de cliente potencial del vertical Gimnasio, priorizando capacidades genéricas reutilizables entre rubros donde aplique.
- **Alcance Acordado (sujeto a especificación detallada en Fase 2):**
  1. **Pago Mixto en POS (Genérico Multi-Rubro):** permitir dividir una misma orden entre $N$ métodos de pago (ej. Efectivo + QR) con impacto coherente en `orders` / `order_payments`, `OrderPaidEvent`, arqueo de `CashShift`, tickets y cola offline Dexie.
  2. **Anuncio Auditivo con Voz Parametrizable en Control de Acceso:** evolución sobre el beep actual en `/gym/kiosk` (y opcionalmente Recepción) mediante Web Speech API (`speechSynthesis`) + fallback a tono; configurable por sucursal (modo y plantillas editables de saludo/rechazo discreto).
  3. **Flujo Exprés de Pase Diario sin Registro Obligatorio:** verificar que el flujo POS para vender ítems `SERVICE` de sesión única sin asociar `customer_id` sea claro y sin fricciones en UI y documentarlo en Wiki/guía (opción de nombre referencial libre sin crear ficha en `customers`).
  4. **Marcado Independiente sin Robar Foco al Cajero (`KioskInputStrategy`):** soporte mediante Patrón Strategy para hardware dedicado en PC compartida con 2 monitores (ej. `LocalHardwareBridgeStrategy` / `WebSerialStrategy` / `WebHidStrategy` / `StandardFocusStrategy`), documentado por sistema operativo y extensible a futuros lectores de huella/RFID.

---

<a id="pb-104"></a>
### PB-104 [`INI-01`] [GYM/STAFF/FINANCE]: Gestión de Coaches / Colaboradores y Políticas de Comisiones *(Evolucionado)*
- **Estado:** `Reemplazado y ampliado por PB-109 y PB-110` — Ver [`ADR-0041`](../../adr/0041_staff_scheduling_and_operational_compensation.md).

---

<a id="pb-109"></a>
### PB-109 [`INI-01`] [STAFF/COMPENSATION]: Personal Multi-Vertical, Coberturas y Compensación Operativa Desacoplada
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P1 - Alta (Sprint 10 — Hilo B)`
- **Estado:** `Etapa 1 Completada (ADR-0041)`
- **ADR Vinculado:** [`ADR-0041`](../../adr/0041_staff_scheduling_and_operational_compensation.md)
- **Alcance Acordado:**
  1. **Etapa 1 (`V55`, `TASK-1056`, `TASK-1058`, `TASK-1059`, `TASK-1061` — ✅ Completada):** Módulo agnóstico `modules.staff` (`staff_members`, categorías operativas, vínculo `INTERNAL`/`EXTERNAL_CONTRACTOR` y enlace 1:1 opcional con `app_users`), `StaffArchiveGuard` + Papelera `STAFF`, migración de `coaches`/`coach_commission_entries`, aplicación `/staff` con 3 pestañas desacopladas (*Colaboradores*, *Coberturas y Excepciones*, *Evaluación y Pagos*) y módulo `modules.compensation` (evidencia Turnos × Asistencias deduplicadas, políticas `MANUAL_ONLY`, `FIXED_PERIOD`, `HOURLY`, `FIXED_PER_SHIFT`, `PER_ATTENDEE`, y cortes `DRAFT → APPROVED → PAID/VOIDED` aislados de Finanzas).
  2. **Etapa 2 *(Pendiente post-feedback UAT de Etapa 1 — puntos de extensión reservados en `ADR-0041`)*:** Marcación real de entrada/salida de colaboradores en Recepción/Kiosco (`staff.attendance_enforcement_mode = STRICT_CHECKIN`) y políticas avanzadas por tramos/bonos sobre umbral (`TIERED_ATTENDANCE`, `BASE_PLUS_THRESHOLD`).

---

<a id="pb-110"></a>
### PB-110 [`INI-01`] [SCHEDULING/GYM]: Horarios, Turnos, Disciplinas, Salones y Cómputo Deduplicado de Asistencias
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P1 - Alta (Sprint 10 — Hilo B)`
- **Estado:** `Etapa 1 Completada (ADR-0041)`
- **ADR Vinculado:** [`ADR-0041`](../../adr/0041_staff_scheduling_and_operational_compensation.md)
- **Alcance Acordado:**
  1. **Etapa 1 (`V55`, `TASK-1057`, `TASK-1058`, `TASK-1059`, `TASK-1060`):** Módulo `modules.scheduling` (`disciplines`, `schedule_spaces`, `shift_templates` recurrentes, proyección híbrida + excepciones `shift_occurrences`), detección de solapamientos y disciplina abierta por defecto (`is_default_open`), parámetro `scheduling.attendance_dedup_minutes` (default `60` min) sin alterar `attendance_logs`, Papelera `SCHEDULING`, nueva sección `EQUIPO Y HORARIOS` en App Launcher y aplicación `/scheduling` (Calendario Semanal/Cronológico, Plantillas, Disciplinas y Salones).
  2. **Etapa 2 *(Pendiente post-feedback UAT de Etapa 1)*:** Vínculo formal **Planes/Suscripciones ↔ Disciplinas/Turnos** en modos `OPEN`, `REFERENTIAL` y `STRICT` con validación en Recepción/Kiosco.

---

<a id="pb-103"></a>
### PB-103 [`INI-04`] [REPORTING/ANALYTICS/UI]: Centro de Reportería Interactiva Screen-First (Gráficos, Tablas e Impresión bajo Demanda)
- **Iniciativa:** `INI-04` — Inteligencia de Negocio, Reportería Interactiva, Fiscal y Presencia Digital SaaS
- **Prioridad:** `P1 - Alta (Sprint 10 — Hilo B)`
- **Estado:** `En Análisis y Co-Diseño`
- **Contexto:** Separado de `modules.reporting` (tickets térmicos) y del futuro Dashboard ejecutivo (`PB-024`), el sistema requiere un **Centro de Reportería Interactiva (`/reports`)** enfocado en usabilidad en pantalla antes que en generar PDFs crudos: visualización con gráficos cuando aporta valor, tablas estructuradas con filtros, e impresión/exportación opcional sobre la consulta visible en cualquier momento.
- **Alcance Sprint 10 (por detallar en Fase 2):**
  1. Arquitectura transversal `/reports` filtrada por vertical y permisos RBAC (más accesos directos desde cada módulo hacia `/reports?tab=...`), evaluando librería ligera de gráficos vs SVG nativo (`AGENTS.md` Regla 7).
  2. **Reporte de Control de Accesos (`GYM`):** asistencias, rechazos, horas pico y filtros por rango/sucursal/socio.
  3. **Reporte de Liquidación y Comisiones de Coaches (`PB-104`).**
  4. *(Siguientes fases)* **Reporte de Stock y Valorización** (con `PB-100` en Sprint 11).

---

<a id="pb-101"></a>
### PB-101 [`INI-03`] [PERF/INFRA/SEC]: Auditoría de Rendimiento, Pruebas de Estrés, Dimensionamiento de Capacidad y Postura de Seguridad
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P1 - Alta (Prioridad #2 de Sprint 10)`
- **Estado:** `Completado en Sprint 10 — TASK-1048` (`informe_capacidad_base_v1.md`)
- **Contexto:** Antes de escalar comercialmente, es crítico conocer con evidencia empírica cuántos **tenants y usuarios concurrentes** soporta la infraestructura actual (`VM 1: 1 OCPU / 8 GB`, `VM 2 Postgres: 1 OCPU / 4 GB`, `HikariCP = 15`, Java 25 Virtual Threads) y validar seguridad bajo carga.
- **Alcance Aprobado:**
  1. **Herramienta y telemetría cero-intrusiva:** Grafana `k6` vía contenedor Docker efímero externo (`scripts/perf/`) + `/actuator/metrics` restringido a localhost/red Docker interna (bloqueado en `Caddyfile.cloud`).
  2. **Escenarios:** `E1` Login/Refresh (`AuthRateLimitFilter` `429`), `E2` Arranque Menú/RBAC (**comparativa Antes vs Después de `PB-102`**), `E3` POS Catalog + Checkout, `E4` Gym Check-in + SSE Kiosco.
  3. **Gate `v1.0.0`:** **`60–100 VUs` realistas con think-time humano** ($\approx 10\text{–}15$ negocios en hora pico) con `p95 < 300 ms`, `0% 5xx` y `hikaricp.connections.pending ≈ 0`, más **rampa de estrés (`50 → 300 VUs`)** para medir el techo real de `1 OCPU` y entregar Informe de Capacidad Base (`docs/testing/`).

---

<a id="pb-102"></a>
### PB-102 [`INI-03`] [PERF/RBAC/NAV]: Caché de Menús Dinámicos y Permisos/Programas Efectivos por Tenant y Rubro
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado en Sprint 10 — TASK-1047` (`ADR-0034`, `0` SQL en warm cache)
- **ADR Vinculado:** [`ADR-0034`](../../adr/0034_selective_caffeine_cache_and_invalidation.md#extensión-sprint-10-pb-102--caché-de-menús-dinámicos-programas-y-permisos-efectivos)
- **Alcance Aprobado:**
  1. Retirar `ensureSeeded()` del hot-path hacia arranque (`ApplicationReadyEvent`) y cachear en Caffeine (`systemPrograms`, `verticalPrograms`, `verticalProfiles`, `tenantVerticalProfile`, `tenantEffectivePermissions`) con claves compuestas multi-tenant.
  2. Invalidación `AFTER_COMMIT` en todas las escrituras de Backoffice/Empresa y publicación de `RolePermissionsChangedEvent(tenantId, null)`.
  3. Intersección automática de permisos en `AuthService` (login/refresh) contra `TenantEffectivePermissionsPort` cuando existan programas `REVOKE`, más `ETag` (`304 Not Modified`) en `GET /api/v1/company/vertical-profile`.

---

<a id="pb-108"></a>
### PB-108 [`INI-01`] [NAV/COMPANY/UX]: Rediseño de Navegación — Hub `⊞ Aplicaciones`, Sidebar Configurable de 1 Nivel y Empresa por Pestañas
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P1 - Alta (Elevado a Sprint 10 antes de PB-102)`
- **Estado:** `Completado en Sprint 10 (TASK-1049 + TASK-1050)`
- **ADR Vinculado:** [`ADR-0040`](../../adr/0040_app_launcher_configurable_sidebar_and_company_tabs.md)
- **Alcance Aprobado:**
  1. **Hub `⊞ Aplicaciones` (`/apps`)** estilo Odoo/Android como pantalla de inicio cuando el usuario tiene `> 1` aplicación (y entrada directa si tiene exactamente `1`), con buscador instantáneo de apps y sub-pestañas, tarjetas independientes por app y pines `📌` por usuario/tenant/rubro.
  2. **Sidebar ultra-limpio de 1 nivel** (cero acordeones) + slot animado **`"En uso ahora"`** para apps abiertas no fijadas, conservando `[☰]` Mini-Rail (`76px`).
  3. **Consolidación `/company`** por pestañas (`Empresa · Sucursales · Personal · Roles · Papelera`) y saneamiento completo de iconos SVG (`SOLAR_ICON_REGISTRY`), permisos de Gimnasio y migración Flyway sobre `system_programs`/`vertical_profiles`.

---

<a id="pb-100"></a>
### PB-100 [`INI-02`] [INVENTORY/ARQ]: Redefinición Integral del Módulo de Inventario Independiente (Genérico e Integrado al POS)
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P1 - Alta (Sprint 10 — Hilo C: Especificación Congelada e Implementación Fullstack)`
- **Estado:** `Especificación Congelada (ADR-0044) — En Construcción por Bloques`
- **ADR Vinculado:** [`ADR-0044`](../../adr/0044_standardized_inventory_categories_lots_packaging_and_ledger.md) · **Prompts UX Stitch:** [`sprint_10_inventory_stitch_prompts.md`](../sprints/sprint_10_inventory_stitch_prompts.md)
- **Origen:** Evolución de `SPRINT-10-PRIO` y consolidación del alcance pendiente de `PB-021` (lotes, compras, mermas).
- **Alcance Congelado (`UC-INV-01` a `UC-INV-09`):**
  1. **Maestro Único sin deuda legacy (`V61`):** Unificación 100% sobre `inventory_item_id` en `branch_stock`, `inventory_lots`, `kardex_movements`, `dishes` (`inventory_qty_per_sale`), `dish_recipes` y `modifiers`, retirando la pestaña/entidad duplicada *Materias Primas* de Catálogo y conservando `CATALOG_RECIPES` como capacidad funcional BOM.
  2. **Árbol Jerárquico de Categorías tipo Plan de Cuentas (`inventory_categories`):** `parent_id + materialized_path`, políticas heredables y **4 naturalezas estándar** (`MERCHANDISE`, `RAW_MATERIAL`, `PACKAGING`, `OPERATIONAL_SUPPLY` para consumibles indirectos como carbón, magnesio o limpieza).
  3. **Unidad Base Inmutable + Presentaciones de Compra (`inventory_item_packagings`):** Soporte `Caja × N -> Unidad Base` con código de barras opcional por unidad y por empaque.
  4. **Lotes Formales (`inventory_lots`), Caducidad `FEFO/FIFO` y Costeo Dual Parametrizable:** `WEIGHTED_AVERAGE` (WAC por defecto) y `LOT_ACTUAL_COST` opcional, bloqueo por defecto de lotes vencidos en ventas POS (`BLOCK_AUTO_DISPATCH` / `WARN_ONLY`).
  5. **Alta Inicial Masiva (`.xlsx` nativo al vuelo con `fastexcel` sin buckets externos + borrador local Dexie), Altas/Bajas Tipificadas, Conteo Físico Ágil (1 sesión) y Reportería Consolidada (`/reports`):** Stock Valorizado, Lotes/Costos vs WAC con Semáforo de Vencimientos y Movimientos/Consumos Operativos.

---

<a id="pb-105"></a>
### PB-105 [`INI-03`] [CORE/CATALOG/INVENTORY/GYM/ARQ]: Gobernanza Transversal de Ciclo de Vida, Soft Delete (`deleted_at`), Impacto en Dependencias y Papelera Centralizada
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P1 - Alta (Sprint 10 — Hilo D; absorbe `PB-056`)`
- **Estado:** `Completado (Oleada 1 V48 + Papelera/RBAC V50 + Oleada 2 V51 + Oleada 3 V52)`
- **ADR Vinculado:** [`ADR-0039`](../../adr/0039_entity_lifecycle_soft_delete_and_dependency_impact.md)
- **Contexto:** Separar formalmente en todas las entidades maestras los 3 estados del ciclo de vida (**Disponibilidad operativa**, **Deshabilitación/Pausa temporal visible `is_active`** y **Eliminación suave `deleted_at`/`deleted_by`**), con SKU inmutable, evaluación pre-vuelo de dependencias en cascada en un modal bloqueante reutilizable, permisos granulares `*:delete` solo Admin por defecto y una **Papelera Centralizada en Empresa** (`/company`) con restauración en estado pausado y bloqueo ante colisión de dato único externo.
- **Desglose Modular por Oleadas:**
  1. **Oleada 1 — Catálogo, POS e Inventario *(implementada en `TASK-1025`–`TASK-1028`, `V48`)*:** `dishes`, `combos`, `categories`, `ingredients`, `modifier_groups`, `daily_menus` e `inventory_items`; puentes `InventoryBridgePort`/`CatalogBridgePort`; cierre de fugas de inactivos y `<app-lifecycle-impact-modal>`.
  2. **Ajuste Transversal *(implementado en `TASK-1044`, `V50`)* + Oleada 2 — Gimnasio, CRM y Motor Comercial *(implementada en `TASK-1045`, `V51`)*:** Papelera única en Empresa, RBAC `*:delete`/`company:recycle_bin`, `membership_plans`, `customers`, `coaches`, `pricing_rules` y `promotions` + cierre fuga `CUSTOMER_INACTIVE`.
  3. **Oleada 3 — Estructura, Seguridad y Reportería *(implementada en `TASK-1046`, `V52`)*:** `branches` *(exclusivamente deshabilitación tras auditoría)*, `app_users` *(bloqueo ante turno `OPEN` para pausa y archivo)*, `roles` y `report_templates`. *(Consolidación visual de `/company` por pestañas implementada en [`PB-108`](#pb-108) en Sprint 10).*

---

<a id="pb-004"></a>
### PB-004 [`INI-02`] [INVENTORY]: Transferencias de Stock entre Sucursales (`StockTransfer`)
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog (Post-núcleo PB-100)`
- **Alcance:** Solicitud, despacho y confirmación de recepción de stock entre sucursales de un mismo inquilino, con control de stock en tránsito y movimientos Kardex correlacionados.

---

<a id="pb-033"></a>
### PB-033 [`INI-02`] [INVENTORY/ARQ]: Modelo de Inventario Parametrizable (Almacén General Centralizado vs Sucursal)
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog (Post-núcleo PB-100)`
- **Alcance:** Parámetro `INVENTORY_DISTRIBUTION_MODEL` (`DIRECT_PER_BRANCH` vs `CENTRAL_WAREHOUSE_HUB`) articulado con transferencias internas (`PB-004`).

---

<a id="pb-024"></a>
### PB-024 [`INI-04`] [FINANCE/BI]: Panel de Analítica, Métricas de Negocio y Rentabilidad Neta (`modules.analytics`)
- **Iniciativa:** `INI-04` — Inteligencia Financiera, Cumplimiento Fiscal y Presencia Digital SaaS
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog (Post-núcleo PB-100)`
- **Alcance:** Utilidad neta real (Ventas POS - Costo Kardex - Gastos Operativos), ticket promedio, ranking de productos/servicios y filtros multi-sucursal aislados por RBAC sobre Design System v3.1.

---

<a id="pb-005"></a>
### PB-005 [`INI-04`] [FINANCE/BI]: Consolidación Financiera y Reportería Multi-Sucursal
- **Iniciativa:** `INI-04` — Inteligencia Financiera, Cumplimiento Fiscal y Presencia Digital SaaS
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog`
- **Alcance:** Vista ejecutiva consolidada para el propietario con múltiples locales: rentabilidad neta agregada, comparativas de ventas entre sucursales y análisis consolidado de gastos y mermas.

---

<a id="pb-107"></a>
### PB-107 [`INI-05`] [NOTIFICATIONS/TELEGRAM]: Integración de Mensajería Operativa con Telegram Bot API
- **Iniciativa:** `INI-05` — Salida a Producción (`Go-Live v1.0.0`) y Comunicaciones Agnósticas
- **Prioridad:** `P1 - Alta`
- **Estado:** `Especificación Aprobada en Sprint 10 (ADR-0043) — Implementación planificada para Sprint 11`
- **Contexto:** Complementar el motor agnóstico de correo transaccional (`PB-106`, administrado en Backoffice y reservado para autenticación y validaciones críticas con Brevo) mediante un canal gratuito e instantáneo vía **Telegram Bot API** para alertas operativas y avisos a dueños/administradores sin consumir cuota de correo.
- **Especificación Congelada (`TASK-1035` / [`ADR-0043`](../../adr/0043_agnostic_notifications_and_telegram_bot.md)):**
  1. Módulo agnóstico `core.notifications` orientado a eventos (`NotificationRequestedEvent`, `NotificationChannelStrategy`: `NOOP` | `TELEGRAM_BOT` vía `RestClient`), bot único de plataforma cifrado AES-256-GCM en Backoffice y backoff nativo ante HTTP `429` (`retry_after`) / desconexión ante HTTP `403`.
  2. Vinculación segura de `chat_id` por usuario/tenant/sucursal vía deep-link `t.me/<Bot>?start=<token>` (hash SHA-256, TTL 15 min) y webhook autenticado con `X-Telegram-Bot-Api-Secret-Token`.
  3. **Top 5 Casos de Uso:** MVP Sprint 11 (**#1** Cierre de Caja/Arqueo, **#2** Anulaciones/Acciones Críticas, **#3** Alertas de Plataforma SuperAdmin); Extensión v2 (**#4** Stock bajo con *cooldown*, **#5** Accesos/Vencimientos Gym y CRM).

---

<a id="pb-115"></a>
### PB-115 [`INI-03`] [WORKFLOW/SDD-ODD/TOKENS]: Evolución del Proceso IA-Humano (SDD vs ODD), Higiene de Contexto y Auditoría de Pruebas
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog` *(Sprint 11 — Post-Salida a Producción)*
- **Criterio Rector:** *¿Cuánto cuesta equivocarse o retomar el contexto?* Si el cambio cruza contratos, cálculos críticos, permisos o varios módulos/equipos, se mantiene el acuerdo formal **SDD** (`ADR`/spec antes de codificar). Si es acotado y reversible, se evita ceremonia innecesaria aplicando **ODD (Organic Driven Development, Gentle-AI)** — implementando y probando directamente sin documentos durables, o dejando un registro recuperable en `odd/tasks/<feature>.md` (alcance, tareas y evidencia) para trabajos sustanciales. *Nunca* es licencia para saltarse pruebas ni asumir decisiones de negocio.
- **Alcance:**
  1. **Análisis SDD + ODD en el Flujo IA-Humano:** Definir matriz de decisión clara (cuándo usar SDD formal vs `odd/tasks/<feature>.md` vs Fast-Track directo) y propuesta de actualización sobre `AGENTS.md` y `.agents/rules/`.
  2. **Escaneo de Fugas, Desactualizaciones e Inconsistencias:** Revisar documentación viva, reglas, skills, ADRs, migraciones y referencias cruzadas para detectar contenido obsoleto, contradicciones, fugas de alcance o información duplicada.
  3. **Compactación de Contexto y Optimización de Tokens:** Identificar archivos/reglas sobrecargados y proponer una estructura más densa, modular y de carga bajo demanda para acelerar turnos y reducir consumo de tokens.
  4. **Escáner de Pruebas (Falsas / Innecesarias):** Auditar suites de Backend, ERP Angular, Backoffice React y E2E para detectar pruebas tautológicas/falsas (que pasarían aun sin implementación real), duplicadas o de bajo valor observable.

---

<a id="pb-116"></a>
### PB-116 [`INI-03`] [DB/PG19/ARQ]: Análisis de Explotación de Capacidades Nativas de PostgreSQL 19
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog` *(Sprint 11+ — Post-Salida a Producción)*
- **Contexto:** Una vez actualizado el motor base de los entornos Docker a `postgres:19-alpine` (`TASK-1081`, compatible con Flyway `12.4.0`, PostgreSQL JDBC `42.7.13`, Hibernate `7.4.5.Final` y Testcontainers `2.0.5`), este hito cubre la evaluación técnica costo-beneficio de adoptar progresivamente características nativas de **PG 17, 18 y 19** donde generen impacto real en el ERP multi-tenant.
- **Puntos de Análisis:**
  1. **UUIDv7 (`uuidv7()` nativo, PG 18+):** Evaluar su adopción para nuevas entidades y tablas de alto volumen (POS, Kardex, `event_publication`, auditoría) frente a UUID v4 aleatorio para reducir fragmentación de índices B-Tree y mejorar velocidad de inserción.
  2. **Async I/O auto-escalable (`io_min_workers` / `io_max_workers`, PG 18–19):** Validar tuning en VM 2 OCI (`1 OCPU / 4 GB RAM`) y medir impacto en reportes consolidados, scans fríos y `VACUUM`.
  3. **B-Tree Skip Scans (PG 18+):** Revisar índices compuestos multi-tenant `(tenant_id, branch_id, ...)` y consultas de `modules.backoffice` o reportes transversales para simplificar o aprovechar índices existentes sin duplicarlos.
  4. **Mantenimiento y almacenamiento (PG 19):** Evaluar rutinas programadas con `REPACK (CONCURRENTLY)` nativo sobre tablas de alta rotación (órdenes POS, `event_publication`, telemetría) y beneficios de compresión **LZ4 por defecto en TOAST** para columnas grandes (`TEXT`/`JSONB`).
  5. **Idempotencia atómica (`INSERT ... ON CONFLICT DO SELECT`, PG 19):** Evaluar simplificación de flujos *get-or-create* y sincronización offline POS por `client_transaction_id`.
  6. **SQL/JSON y uso selectivo de `jsonb` (PG 17–19):** Definir criterio arquitectónico y casos de uso concretos para `JSON_TABLE()`, métodos de texto en `jsonpath` (`lower()`, `upper()`, `btrim()`, `replace()`, `split_part()`) y `COPY ... TO` JSON — aprovechando `jsonb` en **atributos variables por vertical/rubro**, **configuraciones dinámicas por `tenant`/`branch`** y **snapshots inmutables/auditoría**, manteniendo estrictamente relacionales Kardex, finanzas, `tenant_id`/`branch_id` e integridad referencial.
  7. **Backups incrementales (`pg_basebackup`, PG 17+):** Evaluar conveniencia frente al esquema actual de backups lógicos GPG hacia OCI Object Storage.
