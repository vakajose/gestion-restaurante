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
- **Estado:** `En Curso (Fase 1: Investigación de estrategias exitosas de documentación end-user)`
- **Contexto:** La Wiki In-App (`/help/wiki`) actual es funcional pero excesivamente textual y poco amigable para usuarios finales no técnicos durante capacitaciones.
- **Alcance Acordado:**
  1. **Estudio de Estrategias de Documentación End-User:** Investigar enfoques probados en productos modernos (ej. Diátaxis, VS Code Release Notes, Notion/Linear/Stripe/Intercom Help Centers) para elegir la estructura, tono y patrón visual óptimo (y luego estandarizarlo vía `/learn`).
  2. **Rediseño Prioritario de Flujos Principales:** Aplicar el estándar elegido a los flujos clave de capacitación del cliente (arranque/navegación, caja y POS, socios/recepción/kiosco, catálogo e inventario) incorporando recursos visuales/multimedia optimizados.

---

<a id="pb-120"></a>
### PB-120 [`INI-01`] [COMPENSATION/SCHEDULING/GYM]: Planes Multi-Disciplina, Multi-Ingreso Diario y Motor Pluggable de Atribución/Valorización
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P0 - Crítica (Inmediata post-capacitación — Sprint 11)`
- **Estado:** `En Co-Diseño (Propuesta de alternativas lista en sprint_11_multidiscipline_compensation_proposal.md)`
- **Contexto:** El primer cliente lanza área abierta de *Musculación* (sin horario fijo) coexistiendo con clases de *CrossFit*, junto con un **Plan Combinado (`CrossFit 1/día + Musculación libre`)** y **Plan Full multi-ingreso diario**. Se requiere resolver la atribución justa a coaches y la valorización de sesiones sin fricción innecesaria al socio.
- **Alcance Acordado (Fase 1–2 Co-Diseño v2 → Fase 3 Build tras validación con cliente):**
  1. **Capa 0 Estructural:** Vínculo `Plan ↔ Disciplinas / Salones` (`membership_plan_disciplines`) con modo `OPEN` / `REFERENTIAL` / `STRICT` *(base para futuro `PB-121`)*, cupo diario por disciplina, prioridad de atribución y reparto económico configurable `0%–100%` (*Discipline Split*, incluyendo `100% / 0%` con alerta pre-vuelo si la disciplina no tiene coaches asignados).
  2. **Capa 1 Strategy Pattern (`AttendanceAttributionStrategy`) + Precedencia del Operador:** Estrategias automáticas pluggables (`PRIORITY_CASCADE`, `PREFERRED_SCHEDULE_MATCH`, `BEHAVIORAL_INFERENCE`) + sobreescritura transversal **`OPERATOR_OVERRIDE`** (solo operador/regente, **nunca preguntar al socio en kiosco**).
  3. **Capa 2 Valorización y Deduplicación:** Deduplicación acotada a `(socio, disciplina)` y tope configurable multi-ingreso diario (`DAILY_BUDGET_SPLIT` / `PERIOD_CAP`) en `ASSIGNED_CAPACITY` + *Discipline Split* en `SUBSCRIPTION_SESSION_SHARE`.
