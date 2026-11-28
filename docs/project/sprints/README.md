---
title: "Bóveda de Sprints: Histórico, Planificación y Seguimiento"
category: "sprints"
tags:
  - sprints
  - scrum
  - roadmap
  - agile
  - execution-plan
last_updated: "2026-11-25"
status: "active"
---

# 🏃 Bóveda de Sprints: Histórico, Planificación y Seguimiento

Esta carpeta contiene el registro desacoplado de todos los ciclos de desarrollo (Sprints) del proyecto, permitiendo a los desarrolladores y agentes de IA acceder de forma rápida y sin consumo excesivo de tokens al sprint de su interés.

---

## 🗺️ Mapa General de Sprints y Roadmap

| Sprint | Estado | Enfoque Operativo | Entregable / Hito | Archivo de Seguimiento |
| :---: | :---: | :--- | :--- | :--- |
| **Sprint 1** | `COMPLETADO` | Arquitectura Base, Infraestructura, Persistencia y SDD Fundacional | Monolito modular, POS offline Dexie y Kardex | [**`sprint_01_backlog.md`**](./sprint_01_backlog.md) |
| **Sprint 2** | `COMPLETADO` | Aislamiento Multi-Tenant, Promociones, Combos, Desacoplamiento y Suite E2E | Multi-tenant estricto y turnos de caja | [**`sprint_02_backlog.md`**](./sprint_02_backlog.md) |
| **Sprint 3** | `COMPLETADO` | Parametría Multinivel, Onboarding, RBAC Dinámico, Sesiones y Móvil | Release `v0.3.0` certificado | [**`sprint_03_backlog.md`**](./sprint_03_backlog.md) |
| **Sprint 4** | `COMPLETADO` | Fundamentos, Blindaje de Caja, Design System y Menús Diarios | Caja blindada, UI estandarizada y menús ([Planning](./sprint_04_planning.md)) | [**`sprint_04_backlog.md`**](./sprint_04_backlog.md) |
| **Sprint 5** | `COMPLETADO` | Servicio Avanzado: Extras, Modificadores, Cancelaciones, Delivery, Catálogo Visual, Auditoría y Humanización | **Release `v0.5.0`** ([Planning](./sprint_05_planning.md)) | [**`sprint_05_backlog.md`**](./sprint_05_backlog.md) |
| **Sprint 6** | `COMPLETADO` | Cloud OCI (`TASK-609`), Storage S3/R2, DevSecOps, Backoffice SaaS React, GitFlow 4 Ambientes y Estabilización MVP v1 (`TASK-601`–`TASK-635`) | **Staging Nube `v0.6.0-rc.1` + Backoffice React LTS** ([Planning](./sprint_06_planning.md)) | [**`sprint_06_backlog.md`**](./sprint_06_backlog.md) |
| **Sprint 7** | `COMPLETADO` | Bugs UAT, Infra OCI, Acceso sin Slug, Rediseño Catálogo/Combos/Menús, Inventario Desacoplado + Lotes, Precios Avanzados y Reportería Texto (`TASK-701`–`TASK-717`) | **Fundación Desacoplada y Estabilización v2** ([Planning](./sprint_07_planning.md)) | [**`sprint_07_backlog.md`**](./sprint_07_backlog.md) |
| **Sprint 8** | `COMPLETADO` | Arquitectura Base Multi-Rubro (`VerticalProfile`), Onboarding/Login Split-Screen, Menú 2 Niveles, Hardware ESC/POS, Guía Spotlight (`driver.js`), Wiki In-App y Auditoría OWASP (`TASK-801`–`TASK-807`) | **Release v2 Certificado en `feat/sprint-8`** ([Planning](./sprint_08_planning.md)) | [**`sprint_08_backlog.md`**](./sprint_08_backlog.md) |
| **Sprint 9** | `EN PROGRESO` | **Track 9A ✅:** Hardening `@Version`, Caffeine, Sesión `HttpOnly`/Kiosko, Rate Limiting, `core.audit` (`TASK-901`–`TASK-905` + `BUG-901`). **Track 9B (Especificado ✅):** Design System v3.1 `60-30-10`, Stitch UX/UI, POS Agnóstico y Gimnasio MVP v1 (`TASK-906A`–`TASK-911`) | **9A Completado / 9B Listo para Construir** ([Planning](./sprint_09_planning.md) · [Spec 9B](./sprint_09b_technical_spec.md)) | [**`docs/tasks.md`**](../../tasks.md) |

---

## 📌 Relación con el Product Backlog y Notas Históricas

- Cada tarea de los sprints se deriva directamente de un requerimiento priorizado en el [**Product Backlog Vivo**](../product_backlog/README.md) (donde solo se conservan ítems pendientes o parciales; todo lo completado en Sprints 1–6 reside en los backlogs históricos de esta carpeta).
- El archivo raíz [**`docs/tasks.md`**](../../tasks.md) concentra **exclusivamente las tareas activas del Sprint 8 (`TASK-801`–`TASK-807`)**.
