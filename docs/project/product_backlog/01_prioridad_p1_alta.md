---
title: "Product Backlog Vivo: Prioridad P1 (Alta Prioridad)"
category: "product-backlog"
priority: "P1"
tags:
  - backlog
  - p1
  - high-priority
  - sprint-11
last_updated: "2027-01-02"
status: "active"
---

# 🟠 Product Backlog Vivo — Prioridad P1 (Alta Prioridad)

> [!NOTE]
> **Definición de Prioridad P1:** Hitos/Features críticos para crecimiento comercial, eficiencia del proceso de ingeniería, robustez de infraestructura y madurez operativa multi-rubro.  
> **Histórico Archivado:** Todos los ítems P1 completados hasta el **Sprint 10 (`v1.0.0`)** — incluyendo `PB-099`, `PB-100`, `PB-101`, `PB-102`, `PB-103` (v1), `PB-104`, `PB-105` y `PB-108` — residen cerrados en [`docs/project/sprints/sprint_10_backlog.md`](../sprints/sprint_10_backlog.md).  
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P0](./00_prioridad_p0_critica.md) | [Prioridad P2](./02_prioridad_p2_media.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Hitos P1 Pendientes

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado | Planificación |
| :--- | :---: | :--- | :--- | :--- |
| **PB-123** | `INI-05` | Estabilización tras la salida a producción: dinero, stock y continuidad | `En Backlog` | **Primeras semanas tras la salida** |
| **PB-122** | `INI-02` | Almacenes (`STORAGE` vs `COUNTER` Mostrador), Cuadre de Inventario por Turno y Motor Unificado de Autorizaciones | `Construido, sin publicar` | **Sprint 11 (Bloque D)** |
| **PB-119** | `INI-04` | Landing Page Comercial y SEO Técnico para `tecton.work` (`modern-web-guidance` + Stitch) | `Pendiente` | **Sprint 12** |
| **PB-115** | `INI-03` | Optimización Integral IA-Humano: Compactación de Contexto/Tokens, Escaneo Profundo de Pruebas y Estrategia Agéntica (SDD/ODD, Antigravity y Modelos) | `En Backlog` | **Sprint 12** |
| **PB-107** | `INI-05` | Integración de Mensajería Operativa con Telegram Bot API (Canal Desacoplado para Alertas y Dueños) | `Spec Aprobada` | **Sprint 12 (Build `ADR-0043`)** |
| **PB-116** | `INI-03` | Análisis de Explotación de Capacidades Nativas de PostgreSQL 19 | `En Backlog` | **Sprint 12+** |
| **PB-121** | `INI-01` | Modo Estricto de Horarios, Salones y Cupo/Reserva de Clases en Control de Acceso (`STRICT_SCHEDULE_LOCK`) | `En Backlog` | Sprints Futuros *(Post-`PB-120`)* |
| **PB-109** | `INI-01` | Personal Multi-Vertical, Coberturas y Compensación Operativa *(Etapa 2: marcación estricta y tramos)* | `Etapa 1 Cerrada` | Post-feedback UAT |
| **PB-110** | `INI-01` | Horarios, Turnos y Disciplinas *(Etapa 2: vínculo formal Planes ↔ Disciplinas)* | `Etapa 1 Cerrada` | Post-feedback UAT |
| **PB-004** | `INI-02` | Transferencias de Stock entre Sucursales (`StockTransfer`) | `En Backlog` | Candidato Sprint 11+ |
| **PB-033** | `INI-02` | Modelo de Inventario Parametrizable (Almacén General Centralizado vs Sucursal) | `En Backlog` | Candidato Sprint 11+ |
| **PB-024** | `INI-04` | Panel de Analítica, Métricas de Negocio y Rentabilidad Neta (`modules.analytics`) | `En Backlog` | Candidato Sprint 11+ |
| **PB-005** | `INI-04` | Consolidación Financiera y Reportería Multi-Sucursal | `En Backlog` | Futuro |

---

## Detalle de Hitos P1 Pendientes

<a id="pb-123"></a>
### PB-123 [`INI-05`] [FINANCE/INVENTORY/DEVOPS]: Estabilización tras la salida a producción
- **Iniciativa:** `INI-05` — Operación en Producción
- **Prioridad:** `P1 - Alta` (primeras semanas, antes que los demás hitos P1) | **Estado:** `En Backlog`
- **Criterio:** afecta dinero, stock o trabajo diario, pero tiene un procedimiento alterno.
- **Opciones de cada pendiente:** §4 del [corte de producción](../sprints/sprint_11_corte_produccion.md). Las marcadas son recomendación; se deciden al tomar la tarea.
- **Sin tarea todavía:** una devolución en efectivo puede superar el efectivo en caja (dinero). Recomendado: ahora, que el supervisor mire el efectivo antes de autorizar; después, avisar en pantalla.
- **Tareas registradas:**
  - **TASK-1141 [DEVOPS] *(derivada de `TASK-1123`)*:** Vuelta atrás automática si un despliegue falla, respaldo de la base antes de migrar y healthcheck de los dos frontends (hoy solo backend).
  - **TASK-1149 [INVENTORY] [FULLSTACK] *(decidida el 31/12/2026, sin sprint asignado)*:** Elegir el lugar (mostrador o almacén) al recibir mercadería: compras, carga inicial, importación y sobrantes. El mostrador queda por defecto.
  - **TASK-1150 [INVENTORY/FINANCE] [ANÁLISIS] *(futura)*:** Revisar el cuadre de mostrador al cerrar: qué productos se cuentan (hoy todos, ingredientes incluidos) y si debe ser obligatorio u opcional por empresa, para quienes trabajan con todo el almacén.
  - **TASK-1153 [INVENTORY] [BACKEND] *(futura)*:** Que los ingredientes de receta no tengan que estar en el mostrador. Opciones documentadas en §11 de la especificación del Sprint 11: **(A)** la receta descuenta del almacén y el mostrador queda solo para venta directa (recomendada); **(B)** descuenta del mostrador y lo que falte sale solo del almacén. Decidido (01/01/2027): de momento se quedan en el mostrador, sin función nueva.

---

<a id="pb-122"></a>
### PB-122 [`INI-02`] [INVENTORY/FINANCE/AUTH]: Almacenes (`STORAGE` vs `COUNTER` Mostrador), Cuadre de Inventario por Turno y Motor Unificado de Autorizaciones
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro *(articulado con `PB-053` y `PB-033`)*
- **Prioridad:** `P1 - Alta (Sprint 11 — Bloque D)`
- **Estado:** `Construido en Sprint 11 (TASK-1128, V68–V74), entra en el corte de producción del 02/01/2027, pendiente de publicar. Lo que sigue está en PB-123 y PB-124`
- **Diseño vigente (reemplaza el alcance siguiente donde difiera):** [sprint_11_shift_and_counter_reconciliation_design.md](../sprints/sprint_11_shift_and_counter_reconciliation_design.md), `TASK-1134`
- **Alcance Congelado:**
  1. **Almacenes por Sucursal ($N$ en `inventory_warehouses`):** Seed automático de `Mostrador Principal` (`COUNTER`, `is_default_sales_point = true`) y `Almacén Principal` (`STORAGE`); migración cero-downtime de todo el stock existente hacia `COUNTER`; cadena `STORAGE → COUNTER → Catálogo → Lista de Ventas → POS` para rubros con inventario (0 impacto sin inventario).
  2. **Cuadre / Cierre de Inventario por Turno de Cajero:** Trazabilidad opcional de `warehouse_id`/`cash_shift_id` en Kardex, invitación guiada opcional al cerrar caja + parámetro `inventory.require_counter_count_on_shift_close` (default `false`) y `SHIFT_HANDOVER` en `inventory_count_sessions` con acta imprimible.
  3. **Motor Unificado de Autorizaciones (`Strategy/Handler` + `AuthorizationApprovedEvent`):** Pestaña única de Autorizaciones en `/cash-control` (Gasto Menor, Anulación de Venta y `WAREHOUSE_EXTRACTION` Almacén → Mostrador con PIN inline o aprobación remota; prototipado obligatorio en **Google Stitch**).

---

<a id="pb-119"></a>
### PB-119 [`INI-04`] [LANDING/SEO/UX]: Landing Page Comercial y SEO Técnico para `tecton.work`
- **Iniciativa:** `INI-04` — Presencia Digital SaaS, Inteligencia de Negocio y Cumplimiento Fiscal
- **Prioridad:** `P1 - Alta (Sprint 12)`
- **Estado:** `Pendiente`
- **Alcance Acordado:**
  1. Diseñar e implementar la landing page comercial de **`tecton.work`** apoyándose en **Google Stitch** (diseño visual) y el plugin **`modern-web-guidance-plugin`** (Core Web Vitals, HTML semántico, accesibilidad, performance y SEO técnico).
  2. Articular con `PB-065` (`sitemap.xml`, `robots.txt`, metadatos Open Graph / `og:image`, structured data JSON-LD) y reemplazar la redirección temporal `301` de `tecton.work` en `Caddyfile.cloud` cuando esté certificada.

---

<a id="pb-115"></a>
### PB-115 [`INI-03`] [WORKFLOW/TOKENS/QA/AGENTIC]: Optimización Integral IA-Humano (Contexto/Tokens, Escaneo de Pruebas y Estrategia Agéntica)
- **Iniciativa:** `INI-03` — Eficiencia de Ingeniería Agéntica, Rendimiento, Capacidad y Resiliencia
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog` *(Sprint 11 — 3 Estudios Secuenciales)*
- **Alcance en 3 Frentes:**
  1. **Estudio 1 — Compactación y Síntesis de Contexto (Ahorro de Tokens):** Auditar documentación viva, reglas, skills, ADRs y referencias por módulo para sintetizar/resumir áreas donde no se requiere contexto detallado en cada turno, eliminando fugas, duplicaciones y desactualizaciones sin perder información crítica.
  2. **Estudio 2 — Escaneo Profundo de Pruebas Módulo por Módulo:** Auditar suites de Backend, ERP Angular, Backoffice React y E2E para detectar y limpiar pruebas falsas/tautológicas, deprecadas o innecesarias, agilizando la ejecución diaria de los quality gates.
  3. **Estudio 3 — Retrospectiva y Evolución de Estrategia Agéntica (posterior a 1 y 2):** Investigar nuevas formas de interacción humano-agente (incluyendo criterio híbrido **SDD + ODD**), gestión agéntica, nuevas capacidades de Antigravity u otros harnesses/herramientas, actualización sobre modelos disponibles y optimización integral de procedimientos agénticos.

---

<a id="pb-107"></a>
### PB-107 [`INI-05`] [NOTIFICATIONS/TELEGRAM]: Integración de Mensajería Operativa con Telegram Bot API
- **Iniciativa:** `INI-05` — Operación en Producción (`tecton.work`) y Comunicaciones Agnósticas
- **Prioridad:** `P1 - Alta`
- **Estado:** `Especificación Aprobada en Sprint 10 (ADR-0043) — Build planificado para Sprint 11`
- **Especificación Congelada (`TASK-1035` / [`ADR-0043`](../../adr/0043_agnostic_notifications_and_telegram_bot.md)):**
  1. Módulo agnóstico `core.notifications` orientado a eventos (`NotificationRequestedEvent`, `NotificationChannelStrategy`: `NOOP` | `TELEGRAM_BOT` vía `RestClient`), bot único de plataforma cifrado AES-256-GCM en Backoffice y backoff nativo ante HTTP `429` (`retry_after`) / desconexión ante HTTP `403`.
  2. Vinculación segura de `chat_id` por usuario/tenant/sucursal vía deep-link `t.me/<Bot>?start=<token>` (hash SHA-256, TTL 15 min) y webhook autenticado con `X-Telegram-Bot-Api-Secret-Token`.
  3. **Top 5 Casos de Uso:** MVP Sprint 11 (**#1** Cierre de Caja/Arqueo, **#2** Anulaciones/Acciones Críticas, **#3** Alertas de Plataforma SuperAdmin); Extensión v2 (**#4** Stock bajo con *cooldown*, **#5** Accesos/Vencimientos Gym y CRM).

---

<a id="pb-116"></a>
### PB-116 [`INI-03`] [DB/PG19/ARQ]: Análisis de Explotación de Capacidades Nativas de PostgreSQL 19
- **Iniciativa:** `INI-03` — Eficiencia de Ingeniería Agéntica, Rendimiento, Capacidad y Resiliencia
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog` *(Sprint 11+)*
- **Puntos de Análisis:** `uuidv7()` nativo (PG 18+), tuning de Async I/O auto-escalable en VM 2 OCI, B-Tree Skip Scans en índices compuestos multi-tenant, `REPACK (CONCURRENTLY)` y compresión LZ4 por defecto en TOAST, `INSERT ... ON CONFLICT DO SELECT` para idempotencia POS offline, uso selectivo de SQL/JSON `jsonb` (`JSON_TABLE()`, `jsonpath`, `COPY`) y backups incrementales (`pg_basebackup`).

---

<a id="pb-121"></a>
### PB-121 [`INI-01`] [SCHEDULING/ACCESS/GYM]: Modo Estricto de Horarios, Salones y Cupo/Reserva de Clases (`STRICT_SCHEDULE_LOCK`)
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P1 - Alta (Sprints Futuros — Capacidad Multi-Tenant Obligatoria)`
- **Estado:** `En Backlog (Base estructural preparada en PB-120)`
- **Contexto:** Aunque el primer cliente no requiere acceso restrictivo en la etapa inicial, otros gimnasios (CrossFit con aforo por clase, Spinning, Pilates, Artes Marciales) sí exigen vincular estrictamente planes/suscripciones a disciplinas, horarios/turnos y salones específicos con validación en puerta.
- **Alcance:** Habilitar el modo `schedule_enforcement_mode = STRICT` sobre `membership_plan_disciplines` y `customer_subscriptions`, validando en `CheckInPolicyEngine` (Recepción/Kiosco) el horario/salón asignado y control de aforo/reserva de clase, con motivo de rechazo claro en español.

---

<a id="pb-109"></a>
### PB-109 [`INI-01`] [STAFF/COMPENSATION]: Personal Multi-Vertical, Coberturas y Compensación Operativa *(Etapa 2)*
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P1 - Alta` | **Estado:** `Etapa 1 Completada en Sprint 10 (ADR-0041, V55/V60) — Etapa 2 en Backlog`
- **Alcance Pendiente (Etapa 2):** Marcación real de entrada/salida de colaboradores en Recepción/Kiosco (`staff.attendance_enforcement_mode = STRICT_CHECKIN`) y políticas avanzadas por tramos/bonos sobre umbral (`TIERED_ATTENDANCE`, `BASE_PLUS_THRESHOLD`).

---

<a id="pb-110"></a>
### PB-110 [`INI-01`] [SCHEDULING/GYM]: Horarios, Turnos y Disciplinas *(Etapa 2)*
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P1 - Alta` | **Estado:** `Etapa 1 Completada en Sprint 10 (ADR-0041, V55) — Etapa 2 en Backlog`
- **Alcance Pendiente (Etapa 2):** Vínculo formal **Planes/Suscripciones ↔ Disciplinas/Turnos** en modos `OPEN`, `REFERENTIAL` y `STRICT` con validación en Recepción/Kiosco.

---

<a id="pb-004"></a>
### PB-004 [`INI-02`] [INVENTORY]: Transferencias de Stock entre Sucursales (`StockTransfer`)
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog`
- **Alcance:** Solicitud, despacho y confirmación de recepción de stock entre sucursales de un mismo inquilino, con control de stock en tránsito y movimientos Kardex correlacionados.

---

<a id="pb-033"></a>
### PB-033 [`INI-02`] [INVENTORY/ARQ]: Modelo de Inventario Parametrizable (Almacén General Centralizado vs Sucursal)
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog`
- **Alcance:** Parámetro `INVENTORY_DISTRIBUTION_MODEL` (`DIRECT_PER_BRANCH` vs `CENTRAL_WAREHOUSE_HUB`) articulado con transferencias internas (`PB-004`).

---

<a id="pb-024"></a>
### PB-024 [`INI-04`] [FINANCE/BI]: Panel de Analítica, Métricas de Negocio y Rentabilidad Neta (`modules.analytics`)
- **Iniciativa:** `INI-04` — Presencia Digital SaaS, Inteligencia de Negocio y Cumplimiento Fiscal
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog`
- **Alcance:** Utilidad neta real (Ventas POS - Costo Kardex - Gastos Operativos), ticket promedio, ranking de productos/servicios y filtros multi-sucursal aislados por RBAC sobre Design System v3.1.

---

<a id="pb-005"></a>
### PB-005 [`INI-04`] [FINANCE/BI]: Consolidación Financiera y Reportería Multi-Sucursal
- **Iniciativa:** `INI-04` — Presencia Digital SaaS, Inteligencia de Negocio y Cumplimiento Fiscal
- **Prioridad:** `P1 - Alta` | **Estado:** `En Backlog`
- **Alcance:** Vista ejecutiva consolidada para el propietario con múltiples locales: rentabilidad neta agregada, comparativas de ventas entre sucursales y análisis consolidado de gastos y mermas.
