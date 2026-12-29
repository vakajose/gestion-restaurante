---
title: "Sprint 9 Backlog — Hardening Fundacional (9A), Design System v3.1 60-30-10, POS Agnóstico y Vertical Gimnasio MVP v1 (9B)"
category: "sprints"
sprint: 9
status: "completed"
last_updated: "2026-12-04"
---

# 🚀 Sprint 9 Backlog — Histórico de Tareas Completadas

> **Estado del Sprint:** `COMPLETADO Y CERTIFICADO (Track 9A ✅ + Track 9B ✅, tag staging v0.9.0-rc.4 + fix ci.yml a8d0cd8)`  
> **Documento Maestro de Planificación:** [`sprint_09_planning.md`](./sprint_09_planning.md)  
> **Especificación Técnica 9B:** [`sprint_09b_technical_spec.md`](./sprint_09b_technical_spec.md)  
> **Siguiente Ciclo:** [`sprint_10_planning.md`](./sprint_10_planning.md)  
> ⬅️ **Navegación:** [Bóveda de Sprints](./README.md) | [Product Backlog (Iniciativas e Hitos)](../product_backlog/README.md)

---

## 📋 Resumen Ejecutivo del Sprint 9

El Sprint 9 cerró dos frentes principales sobre `feat/sprint-9b-gym` (absorbiendo `feat/sprint-9a-hardening`) y quedó integrado en `develop` (`v0.9.0-rc.1`–`v0.9.0-rc.4`):

1. **Track 9A (Hardening, Caché y Seguridad):** `@Version` $\rightarrow$ `409 Conflict`, `ClientIpResolver`, `11` cachés Caffeine con invalidación `AFTER_COMMIT`, sesión `HttpOnly` + Access Token en RAM compatible con POS offline y Kiosko, Rate Limiting adaptativo (`V33`) y módulo `core.audit` particionable (`V34`).
2. **Track 9B (Design System v3.1, POS Agnóstico y Gimnasio MVP v1):** 8 temas curados `60-30-10` (Tecton, Forest, Océano, Burdeos), Topbar transparente + `<app-drawer>` relativo + SVG offline, POS/Catálogo agnósticos (`V35`), `modules.customers` (`V36`), `modules.subscriptions` + Control de Acceso/SSE/Kiosko (`V37`), activación de `BusinessVertical.GYM`, constructor dinámico de rubros y menú 2 niveles (`V38`), catálogo maestro de programas/overrides (`V39`), `Lista de Ventas` declarativa (`V40`), seeders agnósticos (`V41`), Wiki usuario final con `/diagram-design`, diseño volcánico de Auth/Onboarding y endurecimiento Docker/CI-CD.

---

## ✅ Track 9A — Hardening, Caché Caffeine, Sesión HttpOnly, Rate Limiting y `core.audit`

- [x] **TASK-901 [CORE/SEC/ARQ] (`PB-085`):** Mapeo `@Version` a `409 Conflict`, `ClientIpResolver` (`forward-headers-strategy: framework`), headers Nginx/Caddy preservando cámara/USB en `Permissions-Policy`.
- [x] **TASK-902 [CORE/CATALOG/PERF] (`PB-086`, `ADR-0034`):** Caché selectivo Caffeine (`11` cachés con `recordStats()`) e invalidación `AFTER_COMMIT` sin `allEntries = true`.
- [x] **TASK-903 [AUTH/SEC/UX] (`PB-087`, `ADR-0035`):** Sesión segura `HttpOnly` + Access Token en RAM con salvaguarda POS offline (`F5` + Dexie) y exención Kiosko (`access:checkin_kiosk`) en `IdleTimerService`.
- [x] **TASK-904 [SEC/BACKOFFICE] (`PB-088`, `ADR-0036`, `V33`):** Rate Limiting adaptativo en Auth/Onboarding parametrizable en caliente desde `PlatformSettingsPage`.
- [x] **TASK-905 [CORE/AUDIT/DB] (`PB-089`, `ADR-0036`, `V34`):** Módulo `core.audit` orientado a eventos (`@Async` / `REQUIRES_NEW`) y tabla `tenant_audit_logs` particionable mensualmente.
- [x] **BUG-901 [POS/REPORTING] [HOTFIX]:** Compactado selector de papel en modal de comprobante POS y salida explícita garantizada (`×`, backdrop, `Esc`, `Nueva Venta`).

---

## ✅ Track 9B — Design System v3.1 `60-30-10`, POS Agnóstico, Vertical Gimnasio MVP v1 y Consolidación

- [x] **TASK-906B [UX/UI] [STITCH] (`PB-091`, `ADR-0037`):** Validación en Google Stitch de las 4 vistas estrella (`POS + Sidebar Vivo`, `Socios + Drawer`, `Planes + Drawer N:M`, `Kiosco /gym/kiosk`) y congelación SDD (`ADR-0037`, `ADR-0038`, `sprint_09b_technical_spec.md`).
- [x] **TASK-906A [UX/UI] [DESIGN-SYSTEM] (`PB-091`, `PB-084`, `ADR-0037`):** Design System v3.1 `60-30-10` con 3 niveles de superficie, botones `🎨` + `🌙/☀️`, Topbar transparente transversal, Mini-Rail `76px`, `<app-drawer>` relativo, Sidebars excluyentes (`100vh`) e iconografía 100% SVG offline.
- [x] **TASK-907 [POS/CATALOG] [ARQ/UI] (`PB-092`, `ADR-0038`, `V35`):** `dishes.item_type` (`PHYSICAL_PRODUCT|SERVICE`), `orders.customer_id` lógico, `pos.order_mode_visibility` / `pos.enabled_order_modes`, `customerId` en eventos POS, cableado `VerticalProfileService`, layout POS 3 vistas *in-place* y Dexie offline intacto.
- [x] **TASK-908 [CUSTOMERS] [BACKEND/UI] (`PB-093`, `ADR-0038`, `V36`):** Módulo `modules.customers` (`customers` + `customer_fitness_profiles` + `CustomerCreatedEvent`), `/uploads/customers/**`, permisos `customers:read`/`write` y vista Socios (`/gym/members`).
- [x] **TASK-909 [SUBSCRIPTIONS] [BACKEND/UI] (`PB-094`, `ADR-0038`, `V37`):** Módulo `modules.subscriptions` (`membership_plans`, `membership_plan_branches`, `membership_plan_triggers`, `customer_subscriptions`, `subscription_freezes`), listeners de eventos y vista Planes (`/gym/plans`).
- [x] **TASK-910 [SUBSCRIPTIONS/ACCESS] [BACKEND/UI] (`PB-095`, `ADR-0038`, `V37`):** `access_credentials` (`1:N`) y `attendance_logs` con motor **Chain + Specification + Strategy**, broadcaster SSE, Sidebar Vivo (`100vh`), Recepción (`/gym/reception`) y Kiosco (`/gym/kiosk`) con contingencia Dexie v5 DAL.
- [x] **TASK-911 [GYM/ONBOARDING/NAV] [ALL] (`PB-096`):** Activación `BusinessVertical.GYM`, menú dinámico, presets `GYM_STANDARD`, manuales `/diagram-design` (`docs/manuals/gimnasio/` + Wiki `/help/wiki`), E2E Playwright `sprint9b-gym.spec.ts` y Sync-Always.
- [x] **TASK-912 [BACKOFFICE/COMPANY/NAV] [ALL] (`V38`):** Gestión dinámica de Rubros de Negocio y Constructor de Menú de 2 Niveles (`vertical_profiles`, `VerticalsPage.tsx`).
- [x] **TASK-913 [BACKOFFICE/AUTH/UX] [ALL]:** Proxy Caddy `/api/*` same-origin para cookies `HttpOnly`, keep-alive por actividad + modal de advertencia de inactividad y buscadores en Backoffice.
- [x] **TASK-914 [PLATFORM/RBAC/NAV] [ALL] (`V39`):** Catálogo maestro de programas/rutas/permisos (`system_programs`, `program_permissions`, `vertical_programs`, `tenant_program_overrides`, `tenant_menu_overrides`), selector SVG Nivel 1, desacople `/customers` y `/subscriptions/*`, y pestañas sincronizadas con Nivel 2.
- [x] **TASK-914B [POS/FINANCE/UX] [FRONTEND]:** Generalización de etiquetas de restaurante a terminología agnóstica en POS, Control de Caja y Finanzas.
- [x] **BUG-902 [CATALOG/MENUS] [BACKEND]:** Corrección de duplicación de `"Carta Completa"` en tenants nuevos.
- [x] **TASK-915 [CATALOG/INVENTORY/UX] [ALL]:** Reconceptualización Catálogo Multi-Rubro (`Productos/Servicios`, `Materias Primas`, flujo bidireccional opcional, Filtro Universal, Complementos con `¿Qué es esto?` + Kardex y disparadores generalizados).
- [x] **TASK-916 [CATALOG/SALES-LISTS] [ALL] (`V40`):** Evolución de `Menús` a `Lista de Ventas` declarativa (`INCLUDE`/`EXCLUDE`) con armado en lote por Categoría o Tipado.
- [x] **TASK-917 [DOCS/WIKI/UX] [STITCH]:** Reformulación integral de manuales y Wiki In-App para usuario final con estética Stitch.
- [x] **TASK-918 [UX/STITCH/SHELL] [FRONTEND]:** Pulido visual Stitch v3.1 (Topbar transparente, visor de turno, Drawers push-container, mini-detalle en cobro POS, Kiosco en nueva pestaña).
- [x] **TASK-919 [UX/AGNOSTIC/AUDIT] [ALL]:** Auditoría integral ERP/Backoffice para erradicar terminología exclusiva de restaurante.
- [x] **BUG-903 [UX/SHELL/LAYOUT] [FRONTEND]:** Fijación de `<footer>` global en `app.component.html`.
- [x] **BUG-904 [CATALOG/DB/CONCURRENCY] [BACKEND]:** Corrección de colisión concurrente de `"Catálogo Completo"` mediante `ReentrantLock` segmentado y `PROPAGATION_REQUIRES_NEW`.
- [x] **TASK-920 [BACKOFFICE/ERP/ICONS] [ALL]:** Ampliación de set SVG offline (`SOLAR_ICON_REGISTRY` + `SVG_PATH_MAP`) e input híbrido de iconos en `MenuBuilderEditor.tsx` / `SvgIconPicker.tsx`.
- [x] **TASK-921 [COMPANY/SEEDERS/NAV] [BACKEND]:** Reestructuración de seeder por defecto de `RESTAURANT` alineado a topología `GYM`.
- [x] **TASK-922 [UX/ONBOARDING/THEMES] [ALL]:** Familias cromáticas `Océano` y `Burdeos` (8 temas), persistencia `company.default_theme`, renovación `AuthShell` con fondo volcánico y actualización del wizard.
- [x] **TASK-923 [GOVERNANCE/WORKFLOW] [DOCS]:** Blindaje en reglas de cierre atómico por tarea (TDD `/ub-mode`, `docs/tasks.md` y commit local atómico).
- [x] **BUG-905 [UX/SHELL/ROUTING] [FRONTEND]:** Eliminación de flash/artefacto de `AuthShell` sobre el shell ERP en transición post-login (`fullscreenShell: true`).
- [x] **TASK-924 [DEVSECOPS/CI-CD] [ALL]:** Endurecimiento de los 3 `Dockerfile` (`--platform=$BUILDPLATFORM`, BuildKit cache) y workflows `ci.yml`, `cd-staging.yml`, `cd-production.yml`.
- [x] **BUG-906 [UX/AUTH/CACHE] [FRONTEND]:** Cache-busting (`?v=2`) en `/assets/auth-hero-bg.jpg` (`v0.9.0-rc.4`).
- [x] **BUG-907 [CI/YAML] [INFRA]:** Corrección de clave `with:` duplicada en `security-static` de `.github/workflows/ci.yml` (`a8d0cd8`).

---

## 📌 Notas de Cierre y Traspaso a Sprint 10

- Los 2 recordatorios que figuraban al pie de Sprint 9 (`SPRINT-10-PRIO` sobre Inventario y `SPRINT-10-CACHE` sobre caché de menús/permisos) fueron promovidos formalmente a Hitos en el Product Backlog (`PB-100` y `PB-102`) y planificados para el **Sprint 10**.
- A partir del **Sprint 10**, la organización adopta la taxonomía de 3 niveles: **Iniciativa (`INI-XX`) $\rightarrow$ Hito / Feature (`PB-XXX`) $\rightarrow$ Tareas y Bugs de Ejecución (`TASK-XXXX` / `BUG-XXXX`)**.
