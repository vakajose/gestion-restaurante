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

- [x] **TASK-1103 [WIKI/RESEARCH/DESIGN] [DOCS/STITCH] (`PB-117`):** Investigar estrategias de documentación end-user (Diátaxis adaptado, Notion, Intercom, Linear, Square POS), definir estándar visual/multimedia progresivo sin exponer "Niveles" al usuario, diseñar las **6 pantallas maestras en Stitch** dentro de `PowerFit Gym POS & Attendance` (`projects/16813916984018249661`) y formalizar [`docs/sdd/06_wiki_end_user_standard.md`](./sdd/06_wiki_end_user_standard.md). *(Viabilidad IA analizada → `TASK-1114`; Cambios 1 y 4 de `/learn` quedan pendientes para sesión posterior).*
- [x] **TASK-1104 [WIKI/UX/SHELL] [FRONTEND] (`PB-117`):** Rediseñar la arquitectura base de `/help/wiki` según el estándar aprobado: portada limpia sin chips de nivel ni selector de rubro (auto-filtrado por vertical), vista intermedia de **Operación por Área**, navegación de subnivel en Topbar (`app-module-context-chips`), **scroll relativo al componente** (no global de viewport), parser AST enriquecido sin `[innerHTML]` (stepper, 3 callouts semánticos por color, acordeón *"¿Algo salió mal?"*, `.webp` + lightbox, `<video>` loop `.mp4/.webm`, diagramas SVG) y búsqueda offline con sinónimos y ranking de relevancia (`93` specs / `689` tests, `ng lint` y `ng build` OK).
- [x] **TASK-1111 [ONBOARDING/UX] [FRONTEND] (`PB-117`):** Simplificar la Guía Inicial actual a **Checklist de Primer Día** (panel lateral minimalista de 5 metas sin `GuidedSpotlightService`, sin rutas ni jerga técnica, sin `"Nivel 0"`, auto-ocultable al completarse retirando el botón permanente de la esquina y reactivable desde la portada de la Wiki; bundle inicial `-54.5 kB`, `93` specs / `691` tests, `ng lint` y `ng build` OK).
- [x] **TASK-1112 [WIKI/CONTENT/MEDIA] [FRONTEND/QA] (`PB-117`):** Crear script Playwright reproducible (`frontend/scripts/capture-wiki-media.mjs`), **9 capturas reales `.webp`** optimizadas (`460 KB` total sobre `powerfit-demo`), **2 nuevos diagramas SVG editoriales con énfasis de color** (`anulacion_ticket_stock.svg`, `flujo_turno_caja_pos.svg`) e integrar todo el multimedia en las guías de **Empieza aquí** y **Operación por Área** (`93` specs / `691` tests, `ng lint` y `ng build` OK; micro-clips `.webm` diferidos porque `ffmpeg` no está instalado en el host).
- [x] **TASK-1115 [WIKI/DIAGRAMS/INVENTORY] [FRONTEND/DOCS] (`PB-117`):** Actualizar la skill `sdd-architecture-diagramming` y `doc-architect` para exigir **diagramas editoriales a color (paleta Tecton v3.1)** y **lenguaje 100% no técnico** en manuales/Wiki; redibujar los **3 diagramas SVG de Gimnasio** (`flujo_planes_pos.svg`, `ciclo_vida_suscripcion.svg`, `control_acceso_recepcion_kiosco.svg`) eliminando todo tecnicismo (sincronizando `docs/manuals/gimnasio/diagrams/` `.svg`/`.html` y `03_recepcion_y_kiosco.md`); y agregar **4 sub-guías dedicadas de Inventario y Almacén** (`Stock y Alta de Artículos`, `Compras y Lotes`, `Conteo Físico`, `Movimientos, Cargas y Bajas`) manteniendo la guía existente como introducción del área (`93` specs / `693` tests, `ng lint` y `ng build` OK).
- [ ] **TASK-1113 [WIKI/PARAMS] [FRONTEND/DOCS] (`PB-117` — Fase posterior):** Implementar **Parámetros y Configuración** (tabla filtrable con scroll interno + panel lateral de vista rápida *Activado vs Desactivado* y ejemplo práctico) documentando el 100% de parámetros granulares del sistema (Gimnasio, Caja/POS, Impresoras, Permisos y Empresa).
- [ ] **TASK-1114 [WIKI/AI-ASSISTANT] [BACKEND/FRONTEND/BACKOFFICE] *(Fase futura Sprint 12/13)*:** Diseñar e implementar asistente IA contextual sobre la Wiki, **agnóstico al proveedor/modelo** (configurable desde Backoffice, pre-filtrado determinístico por rubro/permisos sin RAG vectorial inicial, rate-limit, base para control de créditos comerciales y futura opción BYOK por empresa).

---

## 🔴 Bloque 2 (Prioridad #2 Inmediata — Post-Capacitación) — Planes Multi-Disciplina, Multi-Ingreso y Atribución de Compensaciones (`PB-120` / `PB-109` / `PB-110`)

- [ ] **TASK-1124 [COMPENSATION/SCHEDULING/GYM] [ARQ/SDD] (`PB-120`, `PB-109`, `PB-110`, [`ADR-0041`](./adr/0041_staff_scheduling_and_operational_compensation.md)):** Análisis forense y co-diseño v2 de alternativas para **Planes Combinados Multi-Disciplina** (ej. *CrossFit + Musculación* con área abierta sin horario fijo) y **Planes Full con múltiples ingresos diarios**: vínculo `Plan ↔ Disciplinas/Horarios/Salones` (`OPEN`/`REFERENTIAL`/base `STRICT` para futuro `PB-121`), motor pluggable `AttendanceAttributionStrategy` (`PRIORITY_CASCADE`, `PREFERRED_SCHEDULE_MATCH`, `BEHAVIORAL_INFERENCE`) + precedencia absoluta `OPERATOR_OVERRIDE` (solo operador, sin preguntar al socio en kiosco), deduplicación por `(socio, disciplina)` y valorización justa (*Discipline Split* `0%–100%` con alerta pre-vuelo de coaches asignados + *Multi-Access Cap* en `SUBSCRIPTION_SESSION_SHARE`). Propuesta en [`sprint_11_multidiscipline_compensation_proposal.md`](./project/sprints/sprint_11_multidiscipline_compensation_proposal.md) *(renumerada desde `TASK-1111` al integrar `develop`)*.
- [ ] **TASK-1125 [COMPENSATION/SCHEDULING/GYM] [FULLSTACK] (`PB-120`, *bloqueada hasta cierre de `TASK-1124`*):** Implementación del vínculo `membership_plan_disciplines`, las estrategias seleccionadas de `AttendanceAttributionStrategy`, deduplicación por disciplina y reglas de valorización (*Plan Revenue Split* y tope multi-ingreso) en Backend y UI ERP (`/subscriptions/plans`, `/subscriptions/reception`, `/subscriptions/kiosk`, `/staff`).

---

## 🟠 Bloque 3 (Prioridad #3 — Identidad Visual) — Logo #3 y Favicons (`PB-118`)

- [x] **TASK-1105 [BRANDING/ASSETS] [FRONTEND/BACKOFFICE] (`PB-118`):** Crear script genérico reutilizable [`scripts/generate-brand-assets.mjs`](../scripts/generate-brand-assets.mjs) (Playwright Chromium, sin dependencias nuevas), optimizar **Logo #3** (`tmp/icons/tecton_icon_3.png` `3.7 MB` → `tecton-logo.webp` `5.1 KB`, `favicon.ico` multi-tamaño `4.4 KB`, `apple-touch-icon.png` `20.8 KB`, `icon-192.png` `23.2 KB`, `icon-512.png` `126.7 KB`) y cablear en ERP (`frontend/public/`, `index.html`, `manifest.webmanifest`) y Backoffice (`backoffice-frontend/public/`, `index.html`).

---

## 🟠 Bloque 4 (Prioridad #4 — Presencia Digital) — Landing Page y SEO (`PB-119`, `PB-065`)

- [ ] **TASK-1106 [LANDING/SEO/UX] [FRONTEND/INFRA] (`PB-119`, `PB-065`):** Diseñar y construir la Landing Page comercial de **`tecton.work`** con SEO técnico (`sitemap.xml`, `robots.txt`, Open Graph/`og:image`, structured data y Core Web Vitals) apoyándose en **`modern-web-guidance-plugin`** y **Google Stitch**.

---

## 🟠 Bloque 5 — Optimización de Contexto, Auditoría de Pruebas, Datos Locales y Estrategia Agéntica (`PB-115`)

- [ ] **TASK-1101 [CONTEXT/TOKENS] [DOCS/ALL] (`PB-115` — Estudio 1):** Estudio profundo del contexto del proyecto para sintetizar/resumir áreas donde no se requiere detalle completo en cada turno, ahorrar tokens sin perder información relevante y limpiar fugas, duplicaciones o desactualizaciones en docs/reglas/skills/ADRs.
- [ ] **TASK-1107 [QA/TESTS/AUDIT] [ALL] (`PB-115` — Estudio 2):** Escaneo profundo de pruebas módulo por módulo (Backend, ERP Angular, Backoffice React y E2E) para detectar y depurar pruebas falsas/tautológicas, deprecadas o innecesarias y agilizar el procedimiento de testing.
- [x] **TASK-1110 [QA/DB/TEST-DATA] [INFRA/DOCS]:** Crear set modular e idempotente de scripts SQL locales de datos de prueba en `local_data/test-data/` (100% fuera de Git, alineado a `V1`–`V62`): empresas *multi-sucursal* (`powerfit-demo`, `GYM`) y *single-sucursal* (`casona-demo`, `RESTAURANT`), 6 módulos (`00..05*.sql` + `run-all.sh` + `README.md`) y regla operativa en [`.agents/rules/testing-governance.md`](../.agents/rules/testing-governance.md). **Certificado en vivo sobre PostgreSQL 19 `testing-local` (2 corridas idempotentes OK, RBAC + suscripción SaaS + `LOGIN HTTP 200`, corregidos `movement_reason=NULL`, `permission_code`, `POS_AND_SHIFT_ONLY` y `DISH_AS_INVENTORY_UNIT`).**
- [ ] **TASK-1108 [STRATEGY/AGENTIC] [DOCS] (`PB-115` — Estudio 3, posterior a `TASK-1101` y `TASK-1107`):** Retrospectiva y estudio profundo de la estrategia humano-agente: evaluación de modelo híbrido **SDD + ODD**, gestión agéntica, nuevas funcionalidades de Antigravity u otros harnesses, actualización de modelos disponibles y optimización integral de procedimientos agénticos.

---

## 🟡 Bloque 6 — Cola Desplazada / Post-Go-Live (`v1.1.x`)

- [ ] **TASK-1063 [DOCKER/SEC] [DEVOPS] *(trasladada de Sprint 10)*:** Migrar la imagen base archivada `nginxinc/nginx-unprivileged` hacia `nginx/nginx-unprivileged` en `frontend/Dockerfile` y `backoffice-frontend/Dockerfile`, y retirar las excepciones temporales de `.trivyignore` cuando Alpine publique `busybox >= 1.37.0-r35`.
- [ ] **TASK-1109 [NOTIFICATIONS/TELEGRAM] [ALL] (`PB-107`, [`ADR-0043`](./adr/0043_agnostic_notifications_and_telegram_bot.md)):** Implementar MVP de `core.notifications` con canal `TELEGRAM_BOT` (configuración cifrada en Backoffice, vinculación por deep-link y Top 3 alertas MVP: Cierre de Caja, Anulaciones/Acciones Críticas y Alertas Plataforma).
- [ ] **TASK-1102 [DB/PG19/ARQ] [BACKEND/DOCS] (`PB-116`):** Análisis técnico costo-beneficio para aprovechar capacidades nativas de **PostgreSQL 19** (`uuidv7()`, Async I/O en VM 2, B-Tree Skip Scans, `REPACK CONCURRENTLY`, compresión LZ4 en TOAST, `ON CONFLICT DO SELECT`, SQL/JSON `jsonb` selectivo y backups incrementales).
- [ ] **TASK-1022 [CI/HARDWARE] [DEVOPS] *(trasladada de Sprint 10)*:** Configurar bucket/storage para distribuir `tecton-kiosk-bridge` y reactivar el disparo automático en `.github/workflows/build-kiosk-bridge.yml`.
- [ ] **BUG-1101 [COMPANIES/VERTICAL] [BACKEND] *(pospuesta — se resuelve por ahora desde configuración de Programas y Menú en Backoffice)*:** Revisar plantilla vertical `GYM` en `VerticalProfileCatalog` / `ProgramRegistryService`: verificar si **`REPORTS_CENTER`** (`/reports`, incluye reporte interactivo de Inventario) debe venir habilitado por defecto para nuevas empresas de gimnasio.
- [x] **BUG-1102 [RBAC/SECURITY/SHELL] [BACKEND/FRONTEND]:** Separar **proyecciones públicas por tenant** (para cualquier usuario autenticado del mismo tenant, sin exigir permisos de administración) de los permisos `READ` completos de módulo: `GET /api/v1/company/context`, `GET /api/v1/parameters/runtime` (allowlist estricta de flags UI/operativos) y lectura solo-activos en `GET /api/v1/subscription-plans` para roles consumidores (`subscriptions:read`, `customers:read`, `access:checkin`, `access:checkin_kiosk`, `pos:access`). Permisos workaround eliminados de `CASHIER` en `local_data/test-data/00_tenants_and_users.sql`. Verificado: `Backend 468 @Test / SpotBugs 0 / Modulith 5/5`; `ERP 93 specs / 691 tests + ng lint + ng build`.
- [x] **BUG-1103 [UI/TABLE] [FRONTEND]:** Corregir recorte del popover de `<app-column-picker>` dentro de `<app-card>` (`overflow-hidden`) en Control de Caja y cualquier tabla del ERP: posicionamiento `fixed` (`z-[9999]`) calculado desde el botón disparador con clamp/flip vertical en viewport y cierre con `Escape` / scroll / resize (`93` specs / `692` tests, `ng lint` y `ng build` OK).
- [x] **TASK-1116 [UI/APPS] [FRONTEND]:** Retirar el botón redundante **Personalizar accesos** (`isCustomizeMode`) en `/apps` (`AppsLauncherComponent`), manteniendo el anclaje directo en cada tarjeta y **Restaurar barra predeterminada** (`93` specs / `693` tests, `ng lint` y `ng build` OK).
- [x] **TASK-1117 [INVENTORY/CATALOG/SYNC] [BACKEND/FRONTEND]:** Implementar sincronización bidireccional **Opción A + Opción B** sin migraciones SQL: (1) endpoints de lote idempotentes (`/api/v1/catalog/sync/*`) reutilizando `CatalogBridgePort` / `InventoryBridgePort`, (2) vista compartida COMPARE/SYNC (`InventoryCatalogSyncComponent`) integrada como **submenú contextual** en `/inventory` y `/catalog` (ambas direcciones `Inventario → Catálogo` y `Catálogo → Inventario`, buscador, filtros, ordenamiento, seleccionar todos, edición en línea de categoría y precio), y (3) extensión de **Alta Masiva (`.xlsx` / cuadrícula)** con checkbox maestro **Publicar en Catálogo**, header **Seleccionar todos / Deseleccionar todos**, columnas dinámicas `Categoría POS` (default menor `sortOrder`) y `Precio Venta` (obligatorio `> 0` si publica), más sincronización en Wiki `Stock y Alta de Artículos` (`InventoryCatalogSyncIntegrationTest 3/3`, `BulkOnboardingIntegrationTest 2/2`, `RestaurantModularityTests 5/5`, `ERP 94 specs / 695 tests + ng lint + ng build` OK).
- [ ] **TASK-1118 [INVENTORY/CATALOG/AUTO-PARAM] [BACKEND/FRONTEND] *(futura)*:** Evaluar **Opción C** parametrizable por empresa (`inventory.auto_publish_merchandise_to_catalog`, default `false` para restaurantes y activable en gimnasios/retail).
- [ ] **TASK-1119 [CHANGELOG/UX] [BACKEND/FRONTEND/DOCS] *(Sprint 12 / `v1.2.0`)*:** Agregar un **Changelog de Novedades para usuario final** con cada versión publicada en producción, estructurado en 3 categorías legibles (**Funciones nuevas**, **Actualizaciones**, **Bugs corregidos**) indicando el módulo o vista afectada; accesible desde un **botón directo en la Wiki (`/help/wiki`)** (no como un artículo publicado).
- [ ] **TASK-1120 [NOTIFICATIONS/ENRICHED] [BACKEND/FRONTEND/BACKOFFICE] *(Sprint 12 / `v1.2.0`)*:** Extender el motor de notificaciones para soportar **notificaciones enriquecidas con botones de acción** en tiempo real y/o en cola al iniciar sesión, permitiendo a administración/plataforma enviar anuncios a los usuarios (p. ej. aviso de nueva versión publicada con botón **"Ver novedades"** hacia el Changelog de `TASK-1119`).
- [x] **TASK-1121 [DEVOPS/SKILLS] [DOCS]:** Crear skills guiados de despliegue en `.agents/skills/`: `deploy-staging` (tags `vX.Y.Z-rc.N` / `vX.Y.Z-staging.N` con gate local y autorización previa al push) y `deploy-production` (PR hacia `main` vía GitHub MCP/`gh` y tag SemVer final `vX.Y.Z`).
- [x] **TASK-1122 [RELEASE/PROD] [DEVOPS]:** Promover **`v1.1.1`** a Producción (tras `v1.1.1-rc.1` en Staging y fix de `ParameterCacheService`/`CascadingParameterResolver`, `develop → main` vía PR #3 mergeado en `b30802a` + tag SemVer final `v1.1.1` desplegado en `cd-production.yml`; Sprint 11 permanece abierto para tareas restantes).
- [ ] **TASK-1123 [CI/CD/PIPELINES] [DEVOPS]:** Auditar y unificar los pipelines `cd-staging.yml` y `cd-production.yml` para garantizar despliegues limpios a producción: (1) ejecutar tests backend/frontend antes o dentro del pipeline de Staging (o reutilizar artefacto ya verificado en CI), (2) promover **los mismos artefactos/imágenes GHCR** (re-tag por digest en lugar de rebuild en `cd-production.yml`) y (3) eliminar redundancia entre checks de PR y push a `main`.
