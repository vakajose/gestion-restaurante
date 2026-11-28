---
title: "Backlog Activo de Ejecución — Sprint 9 (Track 9A ✅ + Track 9B ✅)"
category: "tasks"
sprint: 9
status: "completed"
tags:
  - tasks
  - sprint-backlog
  - sprint-9
  - sprint-9a
  - sprint-9b
  - gym
  - execution
last_updated: "2026-11-27"
---

# 🚀 Backlog Activo — Sprint 9 (`TASK-901`–`TASK-911`)

> **Rama Activa:** `feat/sprint-9b-gym` *(Track 9A absorbido desde `feat/sprint-9a-hardening`)*  
> **Estado:** `Track 9A COMPLETADO ✅ | Track 9B COMPLETADO Y CERTIFICADO ✅ (Olas 0B–4B)`  
> **Planificación Maestra:** [`sprint_09_planning.md`](./project/sprints/sprint_09_planning.md)  
> **Especificación Técnica 9B:** [`sprint_09b_technical_spec.md`](./project/sprints/sprint_09b_technical_spec.md)  
> **Prompts Stitch 9B:** [`sprint_09b_ux_stitch_prompts.md`](./project/sprints/sprint_09b_ux_stitch_prompts.md)  
> **Histórico Cerrado (Sprints 1–8):** [`docs/project/sprints/README.md`](./project/sprints/README.md)

---

## 📋 Reglas Operativas del Sprint 9B

1. **Orden Estricto por Olas:** `Ola 0B` (Specs/ADRs/Rama ✅) $\rightarrow$ `Ola 1B` (`TASK-906A`, `TASK-907`) $\rightarrow$ `Ola 2B` (`TASK-908`, `TASK-909`, `TASK-910` Backend) $\rightarrow$ `Ola 3B` (`TASK-908`–`TASK-910` Frontend Stitch) $\rightarrow$ `Ola 4B` (`TASK-911`, Quality Gates N1–N4 y Sync-Always).
2. **Flyway Secuencial (`V33`–`V37`):** `V33`–`V34` ya aplicadas en Track 9A; **`V35` (`TASK-907`), `V36` (`TASK-908`), `V37` (`TASK-909`/`TASK-910`)** reservadas para Track 9B. Nunca modificar migraciones ya aplicadas.
3. **Quality Gates Obligatorios:** `cd backend && ./mvnw test` (incluyendo `RestaurantModularityTests` y `FlywayMigrationTest`), `cd frontend && npm run lint && npm test -- --watch=false && npm run build`, `cd backoffice-frontend && npm run lint && npm test -- --run && npm run build`, `./scripts/security/run-security-scan.sh --quick` y E2E Playwright POM. Prohibido `git push` autónomo.
4. **Metodología de Implementación (`V-Model + /ub-mode`) y Manuales (`/diagram-design`):** Toda nueva funcionalidad o modificación del Sprint 9B se implementa progresivamente bajo **V-Model + `/ub-mode`** (TDD honesto, pruebas de comportamiento observable N1–N4, cero pruebas falsas/tautológicas). Los manuales de usuario final (`docs/manuals/gimnasio/` y actualizaciones de manuales existentes) se elaboran con **`/diagram-design`** + explicación clara paso a paso.

---

## ✅ Track 9A — Hardening, Caché Caffeine, Sesión HttpOnly, Rate Limiting y `core.audit` (Completado y Absorbido)

- [x] **TASK-901 [CORE/SEC/ARQ] (`PB-085`):** Mapeo `@Version` a `409 Conflict`, `ClientIpResolver` (`forward-headers-strategy: framework`), headers Nginx/Caddy preservando cámara/USB en `Permissions-Policy`.
- [x] **TASK-902 [CORE/CATALOG/PERF] (`PB-086`, `ADR-0034`):** Caché selectivo Caffeine (`11` cachés con `recordStats()`) e invalidación `AFTER_COMMIT` sin `allEntries = true`.
- [x] **TASK-903 [AUTH/SEC/UX] (`PB-087`, `ADR-0035`):** Sesión segura `HttpOnly` + Access Token en RAM con salvaguarda POS offline (`F5` + Dexie) y exención Kiosko (`access:checkin_kiosk`) en `IdleTimerService`.
- [x] **TASK-904 [SEC/BACKOFFICE] (`PB-088`, `ADR-0036`, `V33`):** Rate Limiting adaptativo en Auth/Onboarding parametrizable en caliente desde `PlatformSettingsPage`.
- [x] **TASK-905 [CORE/AUDIT/DB] (`PB-089`, `ADR-0036`, `V34`):** Módulo `core.audit` orientado a eventos (`@Async` / `REQUIRES_NEW`) y tabla `tenant_audit_logs` particionable mensualmente.
- [x] **BUG-901 [POS/REPORTING] [HOTFIX]:** Compactado selector de papel en modal de comprobante POS y salida explícita garantizada (`×`, backdrop, `Esc`, `Nueva Venta`).

---

## 🏋️ Track 9B — Design System v3.1 `60-30-10`, POS Agnóstico y Vertical Gimnasio MVP v1

### Ola 0B — Co-Diseño, Prototipado Google Stitch y Congelación SDD
- [x] **TASK-906B [UX/UI] [STITCH] (`PB-091`, `ADR-0037`):** Redactar prompts y validar en Google Stitch las 4 vistas estrella (`POS + Sidebar Vivo`, `Socios + Drawer`, `Planes + Drawer N:M`, `Kiosco /gym/kiosk`), congelar `ADR-0037`, `ADR-0038`, `sprint_09b_technical_spec.md` y absorber Track 9A en `feat/sprint-9b-gym`.

### Ola 1B — Design System v3.1, Shell Transparente y POS/Catálogo Agnósticos (`V35`)
- [x] **TASK-906A [UX/UI] [DESIGN-SYSTEM] (`PB-091`, `PB-084`, `ADR-0037`):** Rediseñar `ThemeService` a 4 temas curados `60-30-10` (`tecton-light`/`dark`, `forest-light`/`dark`) con 3 niveles perceptibles en todos los contenedores, botones `🎨` + `🌙/☀️`, Topbar transparente transversal (perfil permanece abajo-izquierda del Sidebar), Mini-Rail `76px` con `shortLabel`, `<app-drawer>` relativo (cambio en vivo en vista + confirmación si `isDirty` en edición), Sidebars absolutos excluyentes (`100vh`) e iconografía 100% SVG offline en `<app-icon>`.
- [x] **TASK-907 [POS/CATALOG] [ARQ/UI] (`PB-092`, `ADR-0038`, `V35`):** Migración `V35` (`dishes.item_type` `PHYSICAL_PRODUCT|SERVICE`, `orders.customer_id` lógico sin columnas de suscripción en `order_items`); parámetros `pos.order_mode_visibility` y `pos.enabled_order_modes`; propagar `customerId` en `OrderPaidEvent`/`OrderCancelledEvent`; cablear `VerticalProfileService` en POS/Catálogo y aplicar nuevo layout POS sin `h1` en Topbar con panel derecho de 3 vistas *in-place* (doble selector de pago sincronizado, presets efectivo/vuelto, combos/descuentos/reglas agnósticos y Dexie offline intacto).

### Ola 2B — Backend Dominio Gimnasio (`modules.customers` `V36` y `modules.subscriptions` `V37`)
- [x] **TASK-908 [CUSTOMERS] [BACKEND/UI] (`PB-093`, `ADR-0038`, `V36`):** Crear módulo `modules.customers` (`customers` universal + `customer_fitness_profiles` 1:1 + `CustomerCreatedEvent`), habilitar `/uploads/customers/**` en Backend/Nginx/Caddy, permisos `customers:read`/`write` y pantalla **Socios (`/gym/members`)** con `<app-drawer>` relativo (QR PNG descargable/rotable, suscripciones, Perfil Fitness y tarjeta *"Próximamente"* para Peso/Altura/Objetivo `PB-097`).
- [x] **TASK-909 [SUBSCRIPTIONS] [BACKEND/UI] (`PB-094`, `ADR-0038`, `V37`):** Crear módulo `modules.subscriptions` (`membership_plans`, `membership_plan_branches`, `membership_plan_triggers` `N:M` por `CATALOG_ITEM` y `CUSTOMER_ONBOARDING` sin colisión con `backoffice.subscription_plans` ni FKs cruzadas, `customer_subscriptions` `@Version` + Patrón State + ajuste inicio diferido con `used_count == 0`, `subscription_freezes` prorrogando `end_date`), listeners `OrderPaidEvent`/`OrderCancelledEvent`/`CustomerCreatedEvent`, anulación auditable `CANCELLED` parametrizable y pantalla **Planes (`/gym/plans`)** con `<app-drawer>`.

### Ola 3B — Control de Acceso, SSE Sidebar Vivo y Kiosco `/gym/kiosk`
- [x] **TASK-910 [SUBSCRIPTIONS/ACCESS] [BACKEND/UI] (`PB-095`, `ADR-0038`, `V37`):** Integrar `access_credentials` (`1:N`) y `attendance_logs` en `modules.subscriptions` con motor **Chain + Specification + Strategy** (`PRESERVE_LIMITED_FIRST`/`CONSUME_LIMITED_FIRST`, anti-rebote `LIMITED_ONLY`, contingencia `OFFLINE_OPTIMISTIC` con Dexie v5 DAL), broadcaster SSE (`fetch` streaming + `Authorization`), **Sidebar Vivo Push-Viewport (`100vh`, `access:live_feed`)**, Vista Recepción (`/gym/reception`, `access:checkin`) y **Kiosco `/gym/kiosk`** (`access:checkin_kiosk`, `fullscreenShell: true`, escáner cámara QR `BarcodeDetector`/`jsQR` + teclado CI + **botón discreto Cerrar sesión**).

### Ola 4B — Activación Vertical `GYM`, Manuales `/diagram-design`, Wiki In-App, QA N1–N4 y Cierre SDD
- [x] **TASK-911 [GYM/ONBOARDING/NAV] [ALL] (`PB-096`):** Activar `BusinessVertical.GYM` (`enabled=true`, Backend + ERP + Backoffice `TenantsPage`), capabilities y menú dinámico en `NavigationRegistryService`, presets `GYM_STANDARD` en Onboarding y listeners Modulith sin ciclos, manuales editoriales `/diagram-design` (`docs/manuals/gimnasio/` + SVGs verificados en Wiki In-App `/help/wiki`), POM Playwright `sprint9b-gym.spec.ts`, suite backend/ERP/Backoffice/DevSecOps y Sync-Always.
- [x] **TASK-912 [BACKOFFICE/COMPANY/NAV] [ALL] (`V38`):** Gestión dinámica de Rubros de Negocio y Constructor de Menú de 2 Niveles (`vertical_profiles`, `BackofficeVerticalController`, `VerticalsPage.tsx` con reordenamiento, edición de títulos de sección/grupo/sub-ítems, promoción/agrupación y visibilidad; consumido en vivo por `NavigationRegistryService` en ERP).
- [x] **TASK-913 [BACKOFFICE/AUTH/UX] [ALL]:** Proxy Caddy `/api/*` same-origin (`testing-local` y `staging.caddy.template`) para cookies `HttpOnly` (`bo_refresh_token`/`erp_refresh_token`), keep-alive proactivo por actividad + modal de advertencia de inactividad en `AuthProvider`/`AppLayout`, y buscadores en configuraciones de Backoffice (`PlatformSettingsPage`, `VerticalsPage`).
- [x] **TASK-914 [PLATFORM/RBAC/NAV] [ALL] (`V39`):** Catálogo Maestro de Programas/Rutas y Recursos (`system_programs`, `program_permissions`, `vertical_programs`, `tenant_program_overrides` relacional `GRANT`/`REVOKE`, `tenant_menu_overrides` `JSONB` Copy-on-Write por tenant), retiro de `capabilities` como fuente de verdad, Selector Visual de Iconos SVG (solo Nivel 1) en Backoffice, desacople contextual de Clientes/CRM (`/customers`) y Suscripciones (`/subscriptions/*`), y sincronización automática de pestañas de módulos (`/catalog`, `/inventory`) con los sub-ítems Nivel 2 del menú dinámico.
- [x] **BUG-902 [CATALOG/MENUS] [BACKEND]:** Corregir duplicación de `"Carta Completa"` en tenants nuevos (`DailyMenuServiceImpl.ensureAndSyncFullCatalogMenuEntity` creando registro con `branch_id=NULL` y otro con `branch_id` específico / concurrencia sin índice único parcial).
- [x] **TASK-915 [CATALOG/INVENTORY/UX] [ALL]:** Reconceptualización de Catálogo Multi-Rubro: `Vendible` (`Productos/Servicios`), `Insumos` $\rightarrow$ **`Materias Primas`** (copia fiel de stock/alerta desde Inventario), flujo bidireccional **opcional** (condicionado a acceso al módulo Inventario) en alta 1-clic desde Catálogo y destino seleccionable por fila/lote en carga masiva de Inventario (`Solo Inventario` | `Vendible Directo` | `Materia Prima`), **Filtro Universal de Vendibles** (`Texto/SKU + Categoría + Tipado + Multiselección`), **Complementos** con botón **`¿Qué es esto?`** + selector Kardex (Materia Prima vs Ítem Inventario), etiquetas agnósticas en Combos/Reglas y Disparadores generalizados a cualquier Vendible.
- [x] **TASK-916 [CATALOG/SALES-LISTS] [ALL] (`V40`):** Evolución de `Menús` a **`Lista de Ventas`** (alias **`Menús`** en plantilla Restaurante): soporte declarativo `INCLUDE` / `EXCLUDE` (sin materializar catálogos completos), armado en lote por Categoría o Tipado (heredando precio/stock real) e ítems individuales con cupo/precio override exclusivo en `INCLUDE`.
- [x] **TASK-917 [DOCS/WIKI/UX] [STITCH]:** Reformulación integral de manuales y Wiki In-App (`/help/wiki` y `/platform/wiki`) orientados 100% a flujos de usuario final (cómo hacer una venta, control de caja, apertura de jornada, etc.) eliminando tecnicismos internos, con renovación visual Stitch.
- [ ] **SPRINT-10-PRIO [INVENTORY/ARQ]:** Estudio profundo y reestructuración del módulo de **Inventario** como módulo independiente (costos, lotes, compras, materias primas, productos directos y base para futuros activos fijos) — *prioridad de apertura Sprint 10*.
- [ ] **SPRINT-10-CACHE [PERF/RBAC/NAV]:** Caché de menús dinámicos y permisos/programas efectivos por tenant y rubro (Backend Spring Cache / Caffeine o Redis con invalidación al guardar overrides en Backoffice + revalidación ligera ETag/versión en ERP) para agilizar la experiencia de usuario.
- [x] **TASK-914B [POS/FINANCE/UX] [FRONTEND]:** Generalizar etiquetas específicas de restaurante en el POS, Control de Caja y Finanzas (`pos.component.*`, `cash-control.component.*`, `shift-sales-detail-view.component.*`: reemplazar textos fijos como *"Comanda"*, *"Plato"*, *"Cocina"* por términos genéricos como *"Pedido"* / *"Venta"* / *"Detalle"*).
- [x] **TASK-918 [UX/STITCH/SHELL] [FRONTEND]:** Ajustes visuales Stitch v3.1: Topbar 100% transparente con controles flotantes independientes y visor de turno en Topbar; retiro de la barra superior fija de POS; Sidebars `<app-drawer>` push-container relativos en Clientes/Planes; mini-detalle de ítems en "Cobrar Pedido" POS; selector compacto de plantilla en Control de Caja; Kiosco en nueva pestaña con icono `external-link`; y footer siempre visible en POS sin scrollbar innecesario.
- [x] **TASK-919 [UX/AGNOSTIC/AUDIT] [ALL]:** Auditoría integral de todos los componentes ERP y Backoffice para erradicar cualquier vestigio de referencias directas a restaurante ("Plato", "Comanda", "Cocina", "Receta", "Mesero") y unificarlos bajo terminología agnóstica o etiquetas dinámicas del rubro.
- [x] **BUG-903 [UX/SHELL/LAYOUT] [FRONTEND]:** Fijar `<footer>` global en el shell principal (`app.component.html`) para mantenerlo visible e inmóvil ante scroll o zoom en cualquier pantalla.
- [x] **BUG-904 [CATALOG/DB/CONCURRENCY] [BACKEND]:** Corregir colisión concurrente de `"Catálogo Completo"` (`uq_daily_menus_full_catalog_branch`) y error `current transaction is aborted` en PostgreSQL mediante `ReentrantLock` segmentado por `(tenantId, branchId)`, `PROPAGATION_REQUIRES_NEW` y `saveAndFlush` condicional en `DailyMenuServiceImpl`.
- [x] **TASK-920 [BACKOFFICE/ERP/ICONS] [ALL]:** Ampliar el set SVG local Offline-First (`SOLAR_ICON_REGISTRY` + `SVG_PATH_MAP` / `ALL_ICON_OPTIONS` con carritos, bolsas, dinero, notas, recibos y gráficos) y habilitar input de texto libre + selector visual + enlace externo a Solar Icons en `MenuBuilderEditor.tsx` / `SvgIconPicker.tsx`.
- [x] **TASK-921 [COMPANY/SEEDERS/NAV] [BACKEND]:** Reestructurar el seeder por defecto de `RESTAURANT` (`VerticalProfileCatalog.buildDefaultRestaurantMenuSections`) con la topología de `GYM` (`Ventas`, `Stock e Inventario`, `Administración`, `Ayuda y Documentación`) y orden personalizado en Catálogo (`Platos y Productos`, `Categorías`, `Menús`, `Combos`, `Complementos`, `Materias Primas`, `Reglas Automáticas`).
- [x] **TASK-922 [UX/ONBOARDING/THEMES] [ALL]:** Incorporar familias cromáticas `Océano` y `Burdeos` (Claro/Oscuro, 8 temas curados 60-30-10 en `ThemeService`/`styles.css`/`ThemeCustomizerComponent`), persistir `company.default_theme` desde Onboarding en backend (`SystemParameter` #36 + `OnboardingRequest.defaultTheme`), renovar `AuthShell` con fondo geológico volcánico (`auth-hero-bg.jpg`), título minimalista sin círculo inicial y fusión continua `transparent → var(--bg-canvas)`, y actualizar Pasos 2, 3 y 4 del wizard con ilustraciones flat-vector SVG, selector de tema en vivo y marca de agua en confirmación.
- [x] **TASK-923 [GOVERNANCE/WORKFLOW] [DOCS]:** Blindar en `AGENTS.md`, `.agents/rules/testing-governance.md` y `.agents/rules/multi-agent-squad-protocol.md` el protocolo obligatorio de cierre atómico por tarea (aplicable sin excepciones a tareas rápidas y hotfixes): TDD estricto `/ub-mode` (`Red → Green → Refactor`), registro inmediato en `docs/tasks.md` y commit local atómico obligatorio (manteniendo prohibido `git push` autónomo).
- [x] **BUG-905 [UX/SHELL/ROUTING] [FRONTEND]:** Eliminar el artefacto visual (cuadro con fragmento de fondo volcánico de `AuthShell` encajado en el shell ERP durante 1–3s al autenticar desde `/auth/login` o `/onboarding`) declarando `fullscreenShell: true` en las rutas públicas (`''`, `auth/login`, `login`, `t/:slug`, `onboarding`) y añadiendo `shouldRenderErpShell` / `isPublicShellUrl()` en `AppComponent` bajo TDD estricto (`Red → Green`).
- [x] **TASK-924 [DEVSECOPS/CI-CD] [ALL]:** Optimizar y endurecer los 3 `Dockerfile` (`FROM --platform=$BUILDPLATFORM` en builders para evitar QEMU ARM64 crashes, caché BuildKit `--mount=type=cache` y `apk upgrade --no-cache` en `backend/Dockerfile`) y los workflows `ci.yml`, `cd-staging.yml` y `cd-production.yml` (permisos mínimos por job, `persist-credentials: false`, `security-gate` en staging, `cache-to` en prod y limpieza `trap` de `~/.ssh`).
- [x] **BUG-906 [UX/AUTH/CACHE] [FRONTEND]:** Agregar cache-busting (`?v=2`) a `/assets/auth-hero-bg.jpg` en `AuthShellComponent` bajo TDD estricto (`Red → Green`) para forzar la descarga de la nueva imagen volcánica sin depender de caché del navegador/proxy.
- [x] **BUG-907 [CI/YAML] [INFRA]:** Corregir clave `with:` duplicada en `security-static` de `.github/workflows/ci.yml` que provocaba error de parseo YAML y disparos fallidos de `CI Pipeline` al pushear a `develop`.
