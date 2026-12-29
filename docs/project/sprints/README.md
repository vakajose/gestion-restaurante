---
title: "Bóveda de Sprints: Histórico, Planificación y Seguimiento"
category: "sprints"
tags:
  - sprints
  - scrum
  - roadmap
  - agile
  - execution-plan
last_updated: "2026-12-04"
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
| **Sprint 8** | `COMPLETADO` | Arquitectura Base Multi-Rubro (`VerticalProfile`), Onboarding/Login Split-Screen, Menú 2 Niveles, Hardware ESC/POS, Guía Spotlight (`driver.js`), Wiki In-App y Auditoría OWASP (`TASK-801`–`TASK-814`) | **Release `v0.8.0-rc.2` Certificado** ([Planning](./sprint_08_planning.md)) | [**`sprint_08_backlog.md`**](./sprint_08_backlog.md) |
| **Sprint 9** | `COMPLETADO` | **Track 9A:** Hardening `@Version`, Caffeine, Sesión `HttpOnly`/Kiosko, Rate Limiting, `core.audit`. **Track 9B:** Design System v3.1 `60-30-10`, POS Agnóstico, Gimnasio MVP v1, Menús/Programas Dinámicos (`V38`–`V40`) y DevSecOps (`TASK-901`–`TASK-924`) | **Staging `v0.9.0-rc.4` + CI/CD Hardened** ([Planning](./sprint_09_planning.md) · [Spec 9B](./sprint_09b_technical_spec.md)) | [**`sprint_09_backlog.md`**](./sprint_09_backlog.md) |
| **Sprint 10** | `EN ANÁLISIS` | **3 Hilos Transversales:** **Hilo A:** Rendimiento, Estrés, Capacidad, Seguridad y Caché (`PB-101`, `PB-102`). **Hilo B:** Gimnasio v2 + Pago Mixto (`PB-099`), Coaches (`PB-104`) y Reportería Interactiva (`PB-103`). **Hilo C (Solo Spec):** Inventario Genérico (`PB-100` para Sprint 11) | **Co-Diseño de Hitos por Hilos** ([Planning](./sprint_10_planning.md)) | [**`docs/tasks.md`**](../../tasks.md) |

---

## 📌 Modelo Operativo (3 Niveles)

A partir del Sprint 10 la gobernanza de trabajo sigue una jerarquía transversal de 3 capas:

1. **Iniciativa (`INI-XX`):** Dirección estratégica multi-sprint (vive en [`docs/project/product_backlog/`](../product_backlog/README.md)).
2. **Hito / Feature (`PB-XXX`):** Capacidad entregable de negocio priorizada (`P0`–`P3`); puede evolucionar a lo largo de uno o varios sprints.
3. **Ejecución en Sprint (`TASK-XXXX` / `BUG-XXXX`):** Trabajo atómico extraído hacia [**`docs/tasks.md`**](../../tasks.md) para el Sprint activo (nacen y mueren dentro del mismo Sprint bajo TDD `/ub-mode` y commit local atómico).
