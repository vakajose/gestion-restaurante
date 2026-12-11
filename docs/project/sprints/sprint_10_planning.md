---
title: "Sprint 10 Planning — Gimnasio v2 + Reportería/Coaches, Rendimiento/Caché, Soft Delete, Spec Inventario y Go-Live v1.0.0"
category: "sprints"
sprint: 10
status: "planning"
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
last_updated: "2026-12-10"
---

# 🚀 Sprint 10 Planning — Hilos Transversales de Trabajo

> **Estado del Sprint:** `EN ANÁLISIS Y CO-DISEÑO (Fase 1–2 SDD antes de ejecución)`  
> **Tablero Activo de Ejecución:** [`docs/tasks.md`](../../tasks.md)  
> **Sprint Previo:** [`sprint_09_backlog.md`](./sprint_09_backlog.md) (`v0.9.0-rc.4`)  
> **Product Backlog (Iniciativas e Hitos):** [`docs/project/product_backlog/README.md`](../product_backlog/README.md)

---

## 🧭 Estrategia de Ejecución: Hilos Paralelos Supervisados

Para equilibrar la capacidad de ejecución paralela con IA frente al foco de supervisión humana en el co-diseño, el Sprint 10 se organiza en **5 Hilos independientes** (sin bloquearse entre sí a nivel de análisis), respetando la regla SDD inviolable: **ningún hilo pasa a implementación sin especificación y diseño validados por el usuario**.

| Hilo | Iniciativa | Hitos (`PB`) | Alcance en Sprint 10 | Fases en Sprint 10 |
| :---: | :---: | :--- | :--- | :---: |
| **Hilo A** *(Técnico / Infra)* | **`INI-03`** | [`PB-101`](../product_backlog/01_prioridad_p1_alta.md#pb-101) + [`PB-102`](../product_backlog/01_prioridad_p1_alta.md#pb-102) | **Rendimiento, Estrés, Capacidad, Seguridad y Caché:** definir suite estándar reproducible de carga/estrés, medir techo real de tenants/usuarios en la infra actual (`v0.9.0-rc.4`), auditar postura de seguridad bajo carga, implementar **Caché de Menús y Permisos (`PB-102`)** y trazar plan de escalamiento. | **Análisis + Ejecución completa** |
| **Hilo B** *(Producto / Gimnasio & Transversal)* | **`INI-01`** / **`INI-04`** | 1. [`PB-099`](../product_backlog/01_prioridad_p1_alta.md#pb-099)<br>2. [`PB-104`](../product_backlog/01_prioridad_p1_alta.md#pb-104)<br>3. [`PB-103`](../product_backlog/01_prioridad_p1_alta.md#pb-103) | **Secuencia interna recomendada:**<br>1. **POS & Acceso (`PB-099`):** Pago Mixto (genérico), Voz parametrizable en Kiosco, UX Pase Diario sin registro, y Marcado independiente (`KioskInputStrategy` sin robar foco al cajero).<br>2. **Coaches (`PB-104`):** Directorio de coaches/colaboradores, modalidad con/sin horario y motor de políticas de comisiones.<br>3. **Reportería Interactiva (`PB-103`):** Centro `/reports` screen-first (gráficos + tablas + impresión bajo demanda) conectado a **Accesos (`PB-095`)** y **Coaches (`PB-104`)**. | **Co-Diseño + Ejecución completa** |
| **Hilo C** *(Arquitectura / Estudio)* | **`INI-02`** | [`PB-100`](../product_backlog/01_prioridad_p1_alta.md#pb-100) | **Redefinición Integral del Módulo de Inventario Independiente:** estudio profundo, modelo ER (costos, lotes, compras, materias primas, productos directos, integración POS y base para activos fijos), ADR y contratos `.api`. *(La construcción + Reporte de Stock queda planificada para **Sprint 11**).* | **Solo Fases 1 y 2 (Análisis y Spec Congelada)** |
| **Hilo D** *(Integridad / Ciclo de Vida)* | **`INI-03`** | [`PB-105`](../product_backlog/01_prioridad_p1_alta.md#pb-105) *(absorbe `PB-056`)* | **Gobernanza de Ciclo de Vida, Soft Delete (`deleted_at`), Impacto en Dependencias y Papelera Centralizada (`ADR-0039`):** **Oleada 1** (`TASK-1025`–`TASK-1028`, `V48`) completada; **Oleadas 2–3** (`TASK-1029`–`TASK-1030`) especificadas y aprobadas con Papelera Centralizada en Empresa + RBAC granular (`TASK-1044`) y construcción modular (`TASK-1045` `V49`, `TASK-1046` `V50`). *(Nota: consolidación por pestañas de Empresa registrada en `PB-108` para Sprint 11).* | **Oleada 1 (Done) · Oleadas 2–3 (Spec OK → Build)** |
| **Hilo E** *(Release / Go-Live `v1.0.0`)* | **`INI-05`** | [`PB-106`](../product_backlog/00_prioridad_p0_critica.md#pb-106) + [`PB-107`](../product_backlog/01_prioridad_p1_alta.md#pb-107) | **Salida a Producción (`tecton.work`):** DNS Spaceship + Brevo transaccional mediante motor de correo **agnóstico e independiente administrado en Backoffice**, flujos de auth/recuperación, estudio SDD de **Telegram Bot API (`PB-107`)**, hardening same-origin/Caddy/Docker/housekeeping/CI-CD, pulido multi-vertical, auditoría de seguridad delta, certificación Staging OCI + *Restore Drill*, monitoreo externo y corte `v1.0.0`. *(Bloqueantes antes del corte: Hilo D Oleada 1 + Hilo A `PB-101`/`PB-102`. Excluido para la siguiente versión: `TASK-1022` Kiosk Bridge).* | **Go-Live completo (`PB-106`) · Análisis y Diseño (`PB-107`)** |

---

## 📋 Notas de Gobernanza para Sprint 10

1. **Co-Diseño Obligatorio (`Fase 1` $\rightarrow$ `Fase 2`):** Cada Hito dentro de su hilo debe cerrar primero reglas de negocio, modelo de datos y contratos antes de desglosar `TASK-10XX` en [`docs/tasks.md`](../../tasks.md).
2. **Regla de Cierre de Sprint:** Los Hitos (`PB-XXX`) pueden continuar evolucionando en sprints posteriores (ej. `PB-100` en Sprint 11 o nuevos módulos en `PB-103`), pero **toda `TASK-10XX` / `BUG-10XX` que entre en [`docs/tasks.md`](../../tasks.md) se cierra dentro del Sprint 10**.
3. **Flyway Secuencial:** Última migración aplicada en Sprint 9: **`V41`**. Próxima migración disponible: **`V42`** *(verificar `backend/src/main/resources/db/migration/` antes de crear)*.
4. **Calidad y Commits (`TASK-923`):** TDD estricto (`/ub-mode`: `Red → Green → Refactor`), actualización de `docs/tasks.md` e `inventario_de_pruebas.md` y commit local atómico por tarea (`git push` solo bajo orden explícita).
