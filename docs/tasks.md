---
title: "Tablero Activo de Ejecución — Sprint 10"
category: "tasks"
sprint: 10
status: "planning"
tags:
  - tasks
  - sprint-10
  - execution
last_updated: "2026-12-04"
---

# 🚀 Tablero Activo — Sprint 10 (`TASK-10XX` / `BUG-10XX`)

> **Rama Base:** `develop` *(Sprint 9 archivado en [`sprint_09_backlog.md`](./project/sprints/sprint_09_backlog.md))*  
> **Planificación del Sprint:** [`sprint_10_planning.md`](./project/sprints/sprint_10_planning.md)  
> **Product Backlog (Iniciativas e Hitos):** [`docs/project/product_backlog/README.md`](./project/product_backlog/README.md)  
> **Histórico de Sprints:** [`docs/project/sprints/README.md`](./project/sprints/README.md)

---

## 📋 Reglas de Trabajo del Sprint 10

1. **Taxonomía de 3 Niveles:** Cada tarea o bug (`TASK-10XX` / `BUG-10XX`) pertenece a un **Hito / Feature (`PB-XXX`)** dentro de una **Iniciativa (`INI-XX`)** y debe **iniciar y finalizar dentro del Sprint 10**.
2. **SDD + TDD Estricto (`/ub-mode`):** Toda nueva funcionalidad o ajuste pasa por análisis/especificación (`Fase 1–2`) antes de desglosarse aquí, y se implementa con `Red → Green → Refactor` + pruebas de comportamiento observable (N1–N4).
3. **Quality Gates:** Backend (`./mvnw clean test` + `spotbugs:check -Psecurity`), ERP Angular (`npm run lint && npm test -- --watch=false && npm run build`), Backoffice React (`npm run lint && npm test -- --run && npm run build`), DevSecOps y Playwright POM cuando aplique.
4. **Cierre Atómico:** Al terminar cada tarea, marcar `[x]` aquí, actualizar [`inventario_de_pruebas.md`](./testing/inventario_de_pruebas.md) si cambia cobertura y ejecutar **commit local atómico** (`git push` prohibido sin orden directa).

---

## 🧭 Hitos Activos del Sprint 10 (En Fase de Análisis y Co-Diseño)

### 1. [`INI-01`] `PB-099` (`P1 - #1`) — Evolución del Módulo de Gimnasio v2 y Capacidades Transversales
> *Pendiente de sesión de análisis con las observaciones del cliente para clasificar qué se construye de forma genérica vs específica de `GYM` y desglosar `TASK-10XX`.*

*(Sin tareas asignadas aún — en co-diseño)*

---

### 2. [`INI-03`] `PB-101` + `PB-102` (`P1 - #2`) — Rendimiento, Pruebas de Estrés, Capacidad, Seguridad y Caché de Menús/RBAC
> *Pendiente de definición de estrategia/herramientas estándar de pruebas de carga y análisis arquitectónico de cuellos de botella, límites de capacidad, postura de seguridad y diseño de caché (`PB-102`).*

*(Sin tareas asignadas aún — en co-diseño)*

---

### 3. [`INI-02`] `PB-100` (`P1 - #3`) — Redefinición Integral del Módulo de Inventario Independiente
> *Pendiente de estudio profundo del dominio Inventario (costos, lotes, compras, materias primas, productos directos, integración opcional POS/Catálogo y base para futuros activos fijos).*

*(Sin tareas asignadas aún — en co-diseño)*
