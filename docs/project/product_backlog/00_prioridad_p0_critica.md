---
title: "Product Backlog Vivo: Prioridad P0 (Máxima Prioridad / Crítica)"
category: "product-backlog"
priority: "P0"
tags:
  - backlog
  - p0
  - critical
  - sprint-11
last_updated: "2026-12-29"
status: "active"
---

# 🔴 Product Backlog Vivo — Prioridad P0 (Máxima Prioridad / Crítica)

> [!NOTE]
> **Definición de Prioridad P0:** Requerimientos inmediatos críticos para la adopción del primer cliente en producción (`v1.0.0` en `tecton.work`) o bloqueantes operativos/de marca.  
> **Histórico Archivado:** `PB-106` (Salida a Producción `Go-Live v1.0.0` en `tecton.work`) se cerró en **Sprint 10** ([`sprint_10_backlog.md`](../sprints/sprint_10_backlog.md)).  
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P2](./02_prioridad_p2_media.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Ítems P0 Pendientes

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado | Planificación |
| :--- | :---: | :--- | :--- | :--- |
| **PB-117** | `INI-01` | Rediseño de Wiki y Manuales para Usuario Final (Investigación de Estrategias + Formato Visual/Multimedia) | `En Curso` | **Sprint 11 (Prioridad #1)** |
| **PB-120** | `INI-01` | Planes Multi-Disciplina, Multi-Ingreso Diario y Motor Pluggable de Atribución/Valorización de Compensaciones *(evoluciona `PB-109`/`PB-110`)* | `En Co-Diseño` | **Sprint 11 (Prioridad #2)** |

---

## Detalle de Hitos P0 Pendientes

<a id="pb-117"></a>
### PB-117 [`INI-01`] [WIKI/UX/ONBOARDING]: Rediseño de Wiki y Manuales para Usuario Final
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P0 - Crítica (Capacitación inmediata con primer cliente)`
- **Estado:** `En Curso (Fase 2 completada: Estándar y 6 pantallas Stitch aprobadas en TASK-1103; lista para construcción TASK-1104 / 1111 / 1112)`
- **Contexto:** La Wiki In-App (`/help/wiki`) actual es funcional pero excesivamente textual y poco amigable para usuarios finales no técnicos durante capacitaciones.
- **Alcance Acordado:**
  1. **Estándar y Diseño (`TASK-1103` ✅):** Investigación de referentes (Diátaxis adaptado, Notion, Intercom, Linear, Square POS), 6 pantallas en Stitch (`PowerFit Gym POS & Attendance`) y especificación en [`docs/sdd/06_wiki_end_user_standard.md`](../../sdd/06_wiki_end_user_standard.md).
  2. **Capacitación Inmediata (`TASK-1104`, `TASK-1111`, `TASK-1112`):** Rediseño shell/parser con navegación de subnivel en Topbar y scroll interno por componente, Checklist de Primer Día auto-ocultable, capturas Playwright `.webp`, diagramas SVG a color, micro-clips puntuales y guías completas de *Empieza aquí* y *Operación por Área*.
  3. **Fases Posteriores (`TASK-1113`, `TASK-1114`):** Referencia granular de parámetros (tabla filtrable + vista rápida) y futuro asistente IA contextual agnóstico al proveedor (configurable en Backoffice con control de créditos).

---

<a id="pb-120"></a>
### PB-120 [`INI-01`] [COMPENSATION/SCHEDULING/GYM]: Planes Multi-Disciplina, Multi-Ingreso Diario y Motor Pluggable de Atribución/Valorización
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P0 - Crítica (Inmediata post-capacitación — Sprint 11)`
- **Estado:** `Especificación v4 Consolidada (TASK-1124 [x] — lista para Build + Stitch TASK-1125)`
- **Contexto:** Soporte agnóstico para **$1..N$ disciplinas** (ej. área abierta sin horario fijo coexistiendo con clases dirigidas), planes combinados y planes multi-ingreso diario, resolviendo atribución justa a coaches y valorización sin fricción al socio.
- **Alcance Congelado para Ingeniería (Sprint 11 — `TASK-1125` con prototipado obligatorio en Google Stitch):**
  1. **Capa 0 Estructural:** Vínculo `Plan ↔ Disciplinas/Salones` (`membership_plan_disciplines`), horarios **en el contrato del socio** (`customer_subscription_schedules`, modificables en cualquier momento) y overrides `1:N` en tabla hija **`attendance_discipline_attributions`** (dejando `attendance_logs` intacta).
  2. **Capa 1 Hexagonal Estricta (`domain/` puro + ArchUnit) — Strategy + Chain of Responsibility Configurable:** Cadena ordenada y configurable de 3 estrategias (`OPERATOR_OVERRIDE` con control de rol/permiso cajero, `PREFERRED_SCHEDULE_MATCH`, `PRIORITY_CASCADE` con sub-ordenamiento desacoplado y tolerancia `[-pre, +post]`), ejecución síncrona, cero enums en inglés en UI y nunca preguntando al socio en kiosco.
  3. **Capa 2 Valorización y Deduplicación:** Deduplicación por `(socio, disciplina)`, `DISCIPLINE_SPLIT` (`0%–100%` para $N$ disciplinas + alerta pre-vuelo de coaches) y `multiAccessCapMode` (`DAILY_BUDGET_SPLIT` y `UNCAPPED`; `PERIOD_CAP` diferido).
