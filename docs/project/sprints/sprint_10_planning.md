---
title: "Sprint 10 Planning — Gimnasio v2 + Reportería/Coaches, Rendimiento/Caché, Soft Delete, Spec Inventario y Go-Live v1.0.0"
category: "sprints"
sprint: 10
status: "completed"
tags:
  - sprints
  - planning
  - sprint-10
  - gym
  - reporting
  - coaches
  - performance
  - stress-testing
  - inventory
last_updated: "2026-12-29"
---

# 🚀 Sprint 10 Planning — Hilos Transversales de Trabajo

> **Estado del Sprint:** `COMPLETADO — Release v1.0.0 en Producción (tecton.work)`  
> **Backlog Archivado:** [`sprint_10_backlog.md`](./sprint_10_backlog.md) *(83 tareas + 21 bugs, `V42`–`V62`)*  
> **Sprint Previo:** [`sprint_09_backlog.md`](./sprint_09_backlog.md) (`v0.9.0-rc.4`)  
> **Product Backlog (Iniciativas e Hitos):** [`docs/project/product_backlog/README.md`](../product_backlog/README.md)

---

## 🧭 Estrategia de Ejecución: Hilos Paralelos Supervisados

Para equilibrar la capacidad de ejecución paralela con IA frente al foco de supervisión humana en el co-diseño, el Sprint 10 se organiza en **5 Hilos independientes** (sin bloquearse entre sí a nivel de análisis), respetando la regla SDD inviolable: **ningún hilo pasa a implementación sin especificación y diseño validados por el usuario**.

| Hilo | Iniciativa | Hitos (`PB`) | Alcance en Sprint 10 | Fases en Sprint 10 |
| :---: | :---: | :--- | :--- | :---: |
| **Hilo A** *(Técnico / Infra)* | **`INI-03`** | [`PB-101`](../product_backlog/01_prioridad_p1_alta.md#pb-101) + [`PB-102`](../product_backlog/01_prioridad_p1_alta.md#pb-102) | **Rendimiento, Estrés, Capacidad, Seguridad y Caché:** caché Caffeine de menús/RBAC (`PB-102`, `TASK-1047`: `0` SQL en warm cache + `ETag` + intersección `REVOKE`) y auditoría completa Grafana `k6` + Actuator interno + Gate `v1.0.0` (`60→100 VUs`, `p95 = 23.21 ms`) + rampa `50→300 VUs` (`0%` `5xx`) + fixes TDD de concurrencia e [`informe_capacidad_base_v1.md`](../../testing/informe_capacidad_base_v1.md) (`PB-101`, `TASK-1048`). | **Construcción Completa — Verificado** |
| **Hilo B** *(Producto / Gimnasio & Navegación)* | **`INI-01`** / **`INI-04`** | 1. [`PB-099`](../product_backlog/01_prioridad_p1_alta.md#pb-099)<br>2. [`PB-104`](../product_backlog/01_prioridad_p1_alta.md#pb-104)<br>3. [`PB-103`](../product_backlog/01_prioridad_p1_alta.md#pb-103)<br>4. [`PB-108`](../product_backlog/01_prioridad_p1_alta.md#pb-108) | **Secuencia ejecutada y cierre UX:**<br>1. **POS & Acceso (`PB-099`)**, **Coaches (`PB-104`)** y **Reportería (`/reports`, `PB-103`)** completados.<br>2. **Navegación & App Launcher (`PB-108`, `ADR-0040`):** Hub `/apps`, Sidebar 1-nivel configurable con `"En uso ahora"`, `/company` en pestañas y saneamiento de iconos/permisos (`TASK-1049`–`TASK-1050`) completados previo a `PB-102`. | **Construcción Completa — Verificado** |
| **Hilo C** *(Arquitectura + Build)* | **`INI-02`** | [`PB-100`](../product_backlog/01_prioridad_p1_alta.md#pb-100) | **Redefinición Integral del Módulo de Inventario Independiente:** estudio profundo, `ADR-0044`, migraciones `V61`–`V62`, `StockLedgerEngine` (`FEFO/FIFO`, `WAC/LOT_ACTUAL_COST`), alta masiva `.xlsx`, 4 pestañas Stitch, retiro cero-legacy de `ingredients` y 3 reportes en `/reports` (`TASK-1073`–`TASK-1079`). | **Construcción Completa — Verificado** |
| **Hilo D** *(Integridad / Ciclo de Vida)* | **`INI-03`** | [`PB-105`](../product_backlog/01_prioridad_p1_alta.md#pb-105) *(absorbe `PB-056`)* | **Gobernanza de Ciclo de Vida, Soft Delete (`deleted_at`), Impacto en Dependencias y Papelera Centralizada (`ADR-0039`):** **Oleada 1** (`TASK-1025`–`TASK-1028`, `V48`), **Papelera Centralizada + RBAC `*:delete`** (`TASK-1044`, `V50`), **Oleada 2** (`TASK-1045`, `V51`) y **Oleada 3** (`TASK-1046`, `V52`) completadas. | **Construcción Completa — Verificado** |
| **Hilo E** *(Release / Go-Live `v1.0.0`)* | **`INI-05`** | [`PB-106`](../product_backlog/00_prioridad_p0_critica.md#pb-106) + [`PB-107`](../product_backlog/01_prioridad_p1_alta.md#pb-107) | **Salida a Producción (`tecton.work`):** DNS Spaceship + Brevo transaccional mediante motor de correo **agnóstico e independiente administrado en Backoffice**, flujos de auth/recuperación, estudio SDD de **Telegram Bot API (`PB-107` / `ADR-0043`, build movido a Sprint 11)**, hardening same-origin/Caddy/Docker/housekeeping/CI-CD, pulido multi-vertical, auditoría de seguridad delta, certificación Staging OCI + *Restore Drill*, monitoreo externo y corte `v1.0.0`. *(Bloqueantes antes del corte: Hilo D Oleada 1 + Hilo A `PB-101`/`PB-102`. Excluido para la siguiente versión: `TASK-1022` Kiosk Bridge).* | **Go-Live completo (`PB-106`) · Spec congelada (`PB-107` $\rightarrow$ Build Sprint 11)** |

---

## 📋 Notas de Gobernanza para Sprint 10

1. **Co-Diseño Obligatorio (`Fase 1` $\rightarrow$ `Fase 2`):** Cada Hito dentro de su hilo debe cerrar primero reglas de negocio, modelo de datos y contratos antes de desglosar `TASK-10XX` en [`docs/tasks.md`](../../tasks.md).
2. **Regla de Cierre de Sprint:** Los Hitos (`PB-XXX`) pueden continuar evolucionando en sprints posteriores (ej. `PB-100` en Sprint 11 o nuevos módulos en `PB-103`), pero **toda `TASK-10XX` / `BUG-10XX` que entre en [`docs/tasks.md`](../../tasks.md) se cierra dentro del Sprint 10**.
3. **Flyway Secuencial:** Última migración aplicada en Sprint 9: **`V41`**. Próxima migración disponible: **`V42`** *(verificar `backend/src/main/resources/db/migration/` antes de crear)*.
4. **Calidad y Commits (`TASK-923`):** TDD estricto (`/ub-mode`: `Red → Green → Refactor`), actualización de `docs/tasks.md` e `inventario_de_pruebas.md` y commit local atómico por tarea (`git push` solo bajo orden explícita).
