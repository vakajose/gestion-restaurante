---
title: "Product Backlog Vivo: Prioridad P1 (Alta Prioridad)"
category: "product-backlog"
priority: "P1"
tags:
  - backlog
  - p1
  - high-priority
  - sprint-10
last_updated: "2026-12-04"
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
| **PB-099** | `INI-01` | Evolución del Módulo de Gimnasio v2 y Capacidades Transversales (Feedback Cliente) | `En Análisis` | **Sprint 10 (#1)** |
| **PB-101** | `INI-03` | Auditoría de Rendimiento, Pruebas de Estrés, Dimensionamiento de Capacidad y Seguridad | `En Análisis` | **Sprint 10 (#2)** |
| **PB-102** | `INI-03` | Caché de Menús Dinámicos y Permisos/Programas Efectivos por Tenant y Rubro | `En Backlog` | **Sprint 10 (con `PB-101`)** |
| **PB-100** | `INI-02` | Redefinición Integral del Módulo de Inventario Independiente (Genérico e Integrado al POS) | `En Análisis` | **Sprint 10 (#3)** |
| **PB-004** | `INI-02` | Transferencias de Stock entre Sucursales (`StockTransfer`) | `En Backlog` | Post-`PB-100` |
| **PB-033** | `INI-02` | Modelo de Inventario Parametrizable (Almacén General Centralizado vs Sucursal) | `En Backlog` | Post-`PB-100` |
| **PB-024** | `INI-04` | Panel de Analítica, Métricas de Negocio y Rentabilidad Neta (`modules.analytics`) | `En Backlog` | Post-`PB-100` |
| **PB-005** | `INI-04` | Consolidación Financiera y Reportería Multi-Sucursal | `En Backlog` | Futuro |

---

## Detalle de Hitos P1 Pendientes

<a id="pb-099"></a>
### PB-099 [`INI-01`] [GYM/MULTI-RUBRO]: Evolución del Módulo de Gimnasio v2 y Capacidades Transversales (Feedback Cliente)
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P1 - Alta (Prioridad #1 de Sprint 10)`
- **Estado:** `En Análisis y Co-Diseño`
- **Contexto:** Tras validar el MVP v1 (`PB-093`–`PB-096`) con un cliente real potencial del vertical Gimnasio, surgieron observaciones operativas de alto valor. Muchas de ellas trascienden al gimnasio y pueden diseñarse como **capacidades genéricas reutilizables** para cualquier vertical (Retail, Restaurante, Servicios).
- **Alcance Inicial (por definir en sesión de análisis):**
  1. Levantar y clasificar las observaciones del cliente separando qué corresponde al núcleo transversal (POS, Socios/Clientes, Suscripciones/Planes, Caja, Inventario) vs especialización `GYM`.
  2. Definir entregables atómicos del Sprint 10 en [`sprint_10_planning.md`](../sprints/sprint_10_planning.md) y [`docs/tasks.md`](../../tasks.md) bajo SDD + `/ub-mode`.

---

<a id="pb-101"></a>
### PB-101 [`INI-03`] [PERF/INFRA/SEC]: Auditoría de Rendimiento, Pruebas de Estrés, Dimensionamiento de Capacidad y Postura de Seguridad
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P1 - Alta (Prioridad #2 de Sprint 10)`
- **Estado:** `En Análisis y Co-Diseño`
- **Contexto:** Antes de escalar comercialmente, es crítico conocer con evidencia empírica cuántos **tenants y usuarios concurrentes** soporta la infraestructura actual (`OCI` / Docker Compose / PostgreSQL / Spring Boot / Caddy) sin degradación de latencia, saturación de memoria o bloqueos de BD, y validar los vectores de seguridad asociados bajo carga.
- **Alcance Inicial (por definir en sesión de análisis):**
  1. Investigar y definir la estrategia y herramientas estándar reproducibles (ej. `k6` / `Gatling` / profilers JVM & Postgres, automatizables y asistidas vía Antigravity) sobre escenarios representativos (Login, carga inicial Menú/RBAC, Checkout POS, Check-in SSE/Kiosko, Consultas).
  2. Ejecutar pruebas controladas (en ambiente aislado/local o staging acordado) para medir p95/p99, saturación de pool HikariCP, CPU/RAM y bloqueos en BD.
  3. Revisar hallazgos de seguridad bajo estrés (rate limiting, timeouts, tamaños de payload, fugas en logs/errores).
  4. Entregar un **informe de capacidad** (techo de clientes/usuarios sin cambios) y la **ruta recomendada de escalamiento** cuando se supere ese umbral.

---

<a id="pb-102"></a>
### PB-102 [`INI-03`] [PERF/RBAC/NAV]: Caché de Menús Dinámicos y Permisos/Programas Efectivos por Tenant y Rubro
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog (Candidato Sprint 10 — ligado a PB-101)`
- **Origen:** Recordatorio `SPRINT-10-CACHE` de Sprint 9.
- **Alcance Técnico:**
  1. Cachear en backend (Spring Cache + Caffeine / estrategia alineada con `ADR-0034`) los menús dinámicos resueltos y programas/permisos efectivos por `tenantId` y `verticalCode`.
  2. Garantizar invalidación explícita e inmediata al guardar plantillas de rubro, `tenant_menu_overrides`, `tenant_program_overrides` (`GRANT`/`REVOKE`) o roles en Backoffice/ERP.
  3. Evaluar revalidación ligera en ERP (ETag / versión de configuración) para acelerar carga inicial y navegación sin stale permissions.

---

<a id="pb-100"></a>
### PB-100 [`INI-02`] [INVENTORY/ARQ]: Redefinición Integral del Módulo de Inventario Independiente (Genérico e Integrado al POS)
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P1 - Alta (Prioridad #3 de Sprint 10)`
- **Estado:** `En Análisis y Co-Diseño`
- **Origen:** Evolución de `SPRINT-10-PRIO` y consolidación del alcance pendiente de `PB-021` (lotes, compras, mermas).
- **Contexto:** Aunque Sprint 7/8 desacoplaron técnicamente `modules.inventory` (`InventoryBridgePort` / `ConsumptionResolverPort`), el módulo aún arrastra supuestos iniciales y requiere una **reestructuración profunda** para operar como módulo independiente y **100% genérico** en cualquier rubro (gimnasio, retail, restaurante), integrado limpiamente con POS y Catálogo.
- **Alcance Inicial (por definir en estudio profundo):**
  1. Modelo unificado de inventario: **productos directos vendibles**, **materias primas/insumos**, **lotes y vencimientos**, **costos** (promedio ponderado / historial), **compras/recepción** y **mermas/ajustes**.
  2. Integración opcional y fluida con Catálogo y POS (stock en tiempo real, descuentos por venta, reversión en cancelaciones/devoluciones).
  3. Diseño estructural limpio que deje sentada la base extensible para **futuros activos fijos** (sin mezclar consumo operativo con depreciación/asignación).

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
