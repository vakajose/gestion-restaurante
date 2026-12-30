---
title: "Tablero Activo de Ejecución — Sprint 11"
category: "tasks"
sprint: 11
status: "active"
tags:
  - tasks
  - sprint-11
  - execution
  - short-releases
last_updated: "2026-12-29"
---

# 🚀 Tablero Activo — Sprint 11 (`TASK-11XX` / `BUG-11XX`)

> **Rama Base:** `develop` *(Sprint 10 `v1.0.0` archivado en [`sprint_10_backlog.md`](./project/sprints/sprint_10_backlog.md))*  
> **Product Backlog (Iniciativas e Hitos):** [`docs/project/product_backlog/README.md`](./project/product_backlog/README.md)  
> **Histórico de Sprints:** [`docs/project/sprints/README.md`](./project/sprints/README.md)

---

## 📋 Reglas de Trabajo del Sprint 11 (Post-`/learn` Sprint 10)

1. **Short Releases Funcionales + `RC Freeze`:** Entregas cortas y enfocadas; al cortar `v1.1.x-rc.1` se congela alcance funcional (solo fixes P0 de release/CI/seguridad) y se corre `./scripts/security/run-security-scan.sh --quick` antes de etiquetar.
2. **TDD Estricto (`/ub-mode`) y Tests TZ-Safe:** `Red → Green → Refactor` con comportamiento observable, cero pruebas falsas y fechas/ventanas relativas a `branches.timezone`.
3. **Cierre Atómico:** Al concluir cada tarea, marcar `[x]` aquí, actualizar [`inventario_de_pruebas.md`](./testing/inventario_de_pruebas.md) si cambia cobertura y ejecutar **commit local atómico** (`git push` prohibido sin orden directa).

---

## 🔴 Bloque 1 (Prioridad #1 — Capacitación Primer Cliente) — Wiki y Manuales de Usuario Final (`PB-117`)

- [ ] **TASK-1103 [WIKI/RESEARCH/LEARN] [DOCS] (`PB-117`):** Investigar estrategias exitosas de escritura, estructuración y presentación de manuales/wikis para usuarios finales en productos de referencia (ej. Diátaxis, VS Code Release Notes, Stripe/Linear/Notion/Intercom) y definir en co-diseño el estándar visual/multimedia del proyecto *(retomando luego Cambios 1 y 4 de `/learn`)*.
- [ ] **TASK-1104 [WIKI/UX/MEDIA] [FRONTEND] (`PB-117`):** Rediseñar y enriquecer los flujos principales de la Wiki In-App (`/help/wiki`) aplicando el estándar definido (capturas, recursos visuales/multimedia optimizados y guías escaneables listas para capacitación con el primer cliente).

---

## 🔴 Bloque 2 (Prioridad #2 Inmediata — Post-Capacitación) — Planes Multi-Disciplina, Multi-Ingreso y Atribución de Compensaciones (`PB-120` / `PB-109` / `PB-110`)

- [ ] **TASK-1111 [COMPENSATION/SCHEDULING/GYM] [ARQ/SDD] (`PB-120`, `PB-109`, `PB-110`, [`ADR-0041`](./adr/0041_staff_scheduling_and_operational_compensation.md)):** Análisis forense y co-diseño v2 de alternativas para **Planes Combinados Multi-Disciplina** (ej. *CrossFit + Musculación* con área abierta sin horario fijo) y **Planes Full con múltiples ingresos diarios**: vínculo `Plan ↔ Disciplinas/Horarios/Salones` (`OPEN`/`REFERENTIAL`/base `STRICT` para futuro `PB-121`), motor pluggable `AttendanceAttributionStrategy` (`PRIORITY_CASCADE`, `PREFERRED_SCHEDULE_MATCH`, `BEHAVIORAL_INFERENCE`) + precedencia absoluta `OPERATOR_OVERRIDE` (solo operador, sin preguntar al socio en kiosco), deduplicación por `(socio, disciplina)` y valorización justa (*Discipline Split* `0%–100%` con alerta pre-vuelo de coaches asignados + *Multi-Access Cap* en `SUBSCRIPTION_SESSION_SHARE`). Propuesta en [`sprint_11_multidiscipline_compensation_proposal.md`](./project/sprints/sprint_11_multidiscipline_compensation_proposal.md) *(pendiente validación comercial con el cliente)*.
- [ ] **TASK-1112 [COMPENSATION/SCHEDULING/GYM] [FULLSTACK] (`PB-120`, *bloqueada hasta cierre de `TASK-1111`*):** Implementación del vínculo `membership_plan_disciplines`, las estrategias seleccionadas de `AttendanceAttributionStrategy`, deduplicación por disciplina y reglas de valorización (*Plan Revenue Split* y tope multi-ingreso) en Backend y UI ERP (`/subscriptions/plans`, `/subscriptions/reception`, `/subscriptions/kiosk`, `/staff`).

---

## 🟠 Bloque 3 (Prioridad #3 — Identidad Visual) — Logo #3 y Favicons (`PB-118`)

- [ ] **TASK-1105 [BRANDING/ASSETS] [FRONTEND/BACKOFFICE] (`PB-118`):** Optimizar y comprimir el **Logo #3** (fuente en `/tmp`), generar el set completo de favicons e iconos PWA (`favicon.ico`, `apple-touch-icon`, `192×192`, `512×512`) y configurarlos en ERP (`frontend/`) y Backoffice (`backoffice-frontend/`).

---

## 🟠 Bloque 4 (Prioridad #4 — Presencia Digital) — Landing Page y SEO (`PB-119`, `PB-065`)

- [ ] **TASK-1106 [LANDING/SEO/UX] [FRONTEND/INFRA] (`PB-119`, `PB-065`):** Diseñar y construir la Landing Page comercial de **`tecton.work`** con SEO técnico (`sitemap.xml`, `robots.txt`, Open Graph/`og:image`, structured data y Core Web Vitals) apoyándose en **`modern-web-guidance-plugin`** y **Google Stitch**.

---

## 🟠 Bloque 5 — Optimización de Contexto, Auditoría de Pruebas, Datos Locales y Estrategia Agéntica (`PB-115`)

- [ ] **TASK-1101 [CONTEXT/TOKENS] [DOCS/ALL] (`PB-115` — Estudio 1):** Estudio profundo del contexto del proyecto para sintetizar/resumir áreas donde no se requiere detalle completo en cada turno, ahorrar tokens sin perder información relevante y limpiar fugas, duplicaciones o desactualizaciones en docs/reglas/skills/ADRs.
- [ ] **TASK-1107 [QA/TESTS/AUDIT] [ALL] (`PB-115` — Estudio 2):** Escaneo profundo de pruebas módulo por módulo (Backend, ERP Angular, Backoffice React y E2E) para detectar y depurar pruebas falsas/tautológicas, deprecadas o innecesarias y agilizar el procedimiento de testing.
- [ ] **TASK-1110 [QA/DB/TEST-DATA] [INFRA/DOCS]:** Diseñar e implementar un conjunto modular y ordenado de scripts SQL locales de **datos de prueba** (fuera de Git / en carpeta local ej. `/tmp` o directorio ignorado, reutilizable luego en staging) — sin inflar los seeders funcionales del proyecto. Debe incluir: empresas *multi-sucursal* y *single-sucursal*, datos estructurados por cada módulo, regla operativa para que los agentes carguen estos scripts antes de ejecutar pruebas (evitando validar sobre BD vacía) y revisión obligatoria tras cada migración o cambio de esquema.
- [ ] **TASK-1108 [STRATEGY/AGENTIC] [DOCS] (`PB-115` — Estudio 3, posterior a `TASK-1101` y `TASK-1107`):** Retrospectiva y estudio profundo de la estrategia humano-agente: evaluación de modelo híbrido **SDD + ODD**, gestión agéntica, nuevas funcionalidades de Antigravity u otros harnesses, actualización de modelos disponibles y optimización integral de procedimientos agénticos.

---

## 🟡 Bloque 6 — Cola Desplazada / Post-Go-Live (`v1.1.x`)

- [ ] **TASK-1063 [DOCKER/SEC] [DEVOPS] *(trasladada de Sprint 10)*:** Migrar la imagen base archivada `nginxinc/nginx-unprivileged` hacia `nginx/nginx-unprivileged` en `frontend/Dockerfile` y `backoffice-frontend/Dockerfile`, y retirar las excepciones temporales de `.trivyignore` cuando Alpine publique `busybox >= 1.37.0-r35`.
- [ ] **TASK-1109 [NOTIFICATIONS/TELEGRAM] [ALL] (`PB-107`, [`ADR-0043`](./adr/0043_agnostic_notifications_and_telegram_bot.md)):** Implementar MVP de `core.notifications` con canal `TELEGRAM_BOT` (configuración cifrada en Backoffice, vinculación por deep-link y Top 3 alertas MVP: Cierre de Caja, Anulaciones/Acciones Críticas y Alertas Plataforma).
- [ ] **TASK-1102 [DB/PG19/ARQ] [BACKEND/DOCS] (`PB-116`):** Análisis técnico costo-beneficio para aprovechar capacidades nativas de **PostgreSQL 19** (`uuidv7()`, Async I/O en VM 2, B-Tree Skip Scans, `REPACK CONCURRENTLY`, compresión LZ4 en TOAST, `ON CONFLICT DO SELECT`, SQL/JSON `jsonb` selectivo y backups incrementales).
- [ ] **TASK-1022 [CI/HARDWARE] [DEVOPS] *(trasladada de Sprint 10)*:** Configurar bucket/storage para distribuir `tecton-kiosk-bridge` y reactivar el disparo automático en `.github/workflows/build-kiosk-bridge.yml`.
