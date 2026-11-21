---
title: "Sprint 8 Backlog — Arquitectura Multi-Rubro Base, Onboarding/Login UX, Hardware ESC/POS, Guía Spotlight, Wiki y Auditoría OWASP"
category: "sprints"
sprint: 8
status: "completed"
last_updated: "2026-11-21"
---

# 🚀 Sprint 8 Backlog — Histórico de Tareas Completadas

> **Estado del Sprint:** `COMPLETADO Y CERTIFICADO (7/7 tareas finalizadas, Quality Gates 100% en verde)`  
> **Documento Maestro de Planificación:** [`sprint_08_planning.md`](./sprint_08_planning.md)  
> ⬅️ **Navegación:** [Bóveda de Sprints (Histórico y Planificación)](./README.md) | [Product Backlog (Por Prioridades)](../product_backlog/README.md)  
> **Sprints Históricos:** [Sprint 1](./sprint_01_backlog.md) | [Sprint 2](./sprint_02_backlog.md) | [Sprint 3](./sprint_03_backlog.md) | [Sprint 4](./sprint_04_backlog.md) | [Sprint 5](./sprint_05_backlog.md) | [Sprint 6](./sprint_06_backlog.md) | [Sprint 7](./sprint_07_backlog.md)

---

## 📋 Resumen Ejecutivo del Sprint 8

El Sprint 8 ejecutó **7 tareas (`TASK-801`–`TASK-807`)** organizadas en 4 olas de implementación sobre la rama `feat/sprint-8`:
1. **Ola 1:** Cimientos multi-rubro con `BusinessVertical` / `VerticalProfile` (`V30`, `RESTAURANT` activo y `RETAIL`/`GYM` como `COMING_SOON`), cierre del desacoplamiento `modules.inventory ↔ modules.catalog` mediante `ConsumptionResolverPort` y regla ArchUnit (`TASK-801`), menú lateral declarativo de 2 niveles + popover Mini-Rail, y rediseño integral Split-Screen de **Onboarding (3 pasos) y Login** (`TASK-807`).
2. **Ola 2:** Generalización de políticas de cancelación/devolución multi-rubro (`KITCHEN_PREP_CHECK`, `RESTOCK_OR_DAMAGE`, `NO_PHYSICAL_IMPACT`) en POS e Inventario (`TASK-802`), y motor multi-canal de impresión térmica ESC/POS (`BROWSER_IFRAME`, `WEB_BLUETOOTH`, `WEB_USB_SERIAL`, `NETWORK_TCP` con defensa anti-SSRF) (`TASK-803`).
3. **Ola 3:** Guía Inicial interactiva persistida en BD (`V31`: `user_onboarding_progress`) con **Side Panel**, **Paso 0** (`/t/:slug` + PWA) y **Spotlight visual con `driver.js`** (`TASK-804`), más Wiki in-app con parser Markdown AST 100% libre de XSS en ERP (`/help/wiki`) y Backoffice (`/platform/wiki`) (`TASK-805`).
4. **Ola 4:** Auditoría integral OWASP Top 10 (`docs/security/owasp_sprint8_audit.md`), suite E2E Playwright POM (`sprint8-multivertical.spec.ts`, cero `waitForTimeout`), Quality Gates completos y cierre documental (`TASK-806`).

---

## ✅ Tareas Completadas en Sprint 8

### 🌊 Ola 1 — Base Multi-Rubro, Auth/Onboarding UX y Navegación 2 Niveles

- [x] **TASK-801 [ARQ/FUNC] [BACKEND/NAV/BACKOFFICE] (`PB-072`):**
  - Migración `V30__business_vertical_and_template_profiles.sql` (`tenants.business_vertical`, default `RESTAURANT`).
  - Endpoints `/api/v1/public/verticals` y `/api/v1/company/vertical-profile`, rechazo de registro de rubros `COMING_SOON` (`RETAIL`/`GYM`), onboarding ligero opcional (`branch`, `fullName`, `email` inferidos) y siembra de `DailyMenu` de ejemplo en plantillas de Restaurante.
  - Desacoplamiento `modules.inventory ↔ modules.catalog` mediante `ConsumptionResolverPort` en `core.inventory.api` + test ArchUnit `inventoryShouldNotDependOnCatalogDirectly`.
  - Sidebar declarativo de 2 niveles (`NavigationRegistryService` + acordeón + popover Mini-Rail `76px` + `?tab=`) y selector de vertical en Backoffice (`TenantsPage.tsx`).

- [x] **TASK-807 [AUTH/ONBOARDING] [UI/UX] (`PB-083`):**
  - Asset atmosférico `frontend/public/assets/auth-hero-bg.jpg` y componente compartido `AuthShellComponent` Split-Screen (imagen + degradado izquierda $\rightarrow$ derecha, formulario derecha, adaptación Claro/Oscuro).
  - Enrutamiento inteligente en entrada `/` (`entryRedirectGuard`: slug en URL o `localStorage` $\rightarrow$ `/auth/login`, si no $\rightarrow$ `/onboarding`).
  - Onboarding de 3 pasos animados con confirmación de contraseña en modal, slug editable + ayuda, tarjetas de rubro/plantilla sin checkbox redundante, modal resumen + bienvenida $\rightarrow$ `/pos`, y Login unificado con CTA *"Registra tu Empresa Gratis"*.

### 🌊 Ola 2 — Cancelaciones Multi-Rubro y Hardware Térmico ESC/POS

- [x] **TASK-802 [POS/INVENTORY] [ARQ] (`PB-076`):**
  - Contratos `CancellationPolicy` (`KITCHEN_PREP_CHECK`, `RESTOCK_OR_DAMAGE`, `NO_PHYSICAL_IMPACT`) y `CancellationStockDisposition` (`WASTE`, `RESTOCK`, `NONE`) integrados en `OrderServiceImpl`, `OrderCancelledEvent`, `KardexService` y `CashControlComponent`.

- [x] **TASK-803 [REPORTING/POS] [HARDWARE] (`PB-008`):**
  - Encoder `EscPosEncoderService` (`58mm`/`80mm`) y gestor `ThermalPrinterService` (`BROWSER_IFRAME`, `WEB_BLUETOOTH`, `WEB_USB_SERIAL`, `NETWORK_TCP`).
  - Parámetros `reporting.tcp_printing_enabled` (`false` por defecto) y `reporting.default_printer_mode` en catálogo (`24` parámetros en total), servicio anti-SSRF `TcpPrinterClientService` (`POST /api/v1/reporting/print/tcp`) y panel térmico en `/settings/reporting`.

### 🌊 Ola 3 — Guía Inicial Spotlight (`driver.js`) y Wiki In-App

- [x] **TASK-804 [ONBOARDING/UX] [ERP] (`PB-049`):**
  - Librería `driver.js` (`^1.14.0`), migración `V31__onboarding_guide_progress.sql` (`user_onboarding_progress`) y endpoints aislados por tenant/usuario `GET/PUT /api/v1/company/onboarding-guide`.
  - `GuidedSpotlightService` (Zoneless-safe, `MutationObserver`, temas Claro/Oscuro, salida `"Quitar guía visual / Solo leer"` y tecla `Esc`) y Side Panel `ProductTourComponent` con **Paso 0** (`/t/:slug` copiar enlace + PWA), checklist persistente A–D y atributos `data-tour` en POS, Inventario y Catálogo.

- [x] **TASK-805 [DOCS/UX] [ERP/BACKOFFICE] (`PB-062`):**
  - Parser AST Markdown `parseWikiMarkdown()` libre de `innerHTML` / XSS, Wiki ERP navegable `/help/wiki` filtrada por permisos RBAC y vertical (`NavigationRegistryService`), y Wiki Backoffice `/platform/wiki` (`WikiPage.tsx`).

### 🌊 Ola 4 — Auditoría OWASP Top 10, E2E y Cierre Documental

- [x] **TASK-806 [SEC/QA/DOCS] [ALL] (`PB-058`):**
  - Escaneo DevSecOps (`run-security-scan.sh --quick`), SAST Java (`spotbugs:check -Psecurity`, 0 hallazgos), SCA (`npm audit --omit=dev --audit-level=high`, 0 vulnerabilidades) y acta [`owasp_sprint8_audit.md`](../../security/owasp_sprint8_audit.md).
  - Page Object y especificación E2E `sprint8-multivertical.spec.ts` / `sprint8.page.ts` (Playwright POM, cero `waitForTimeout`/`sleep`), Quality Gates verdes en los 3 módulos y sincronización documental completa.

---

## 🔒 Certificación de Quality Gates

| Componente | Comando | Resultado | Estado |
| :--- | :--- | :--- | :---: |
| **Backend Unit & Integration** | `cd backend && ./mvnw clean test` | `264` tests run, 0 failures, 0 errors | ✅ **PASS** |
| **Spring Modulith ArchUnit** | `RestaurantModularityTests` | `4` tests run, 0 cycles, 0 boundary violations | ✅ **PASS** |
| **SAST Java (SpotBugs)** | `./mvnw -B test-compile spotbugs:check -Psecurity` | `0` bugs, `0` errors | ✅ **PASS** |
| **ERP Frontend Lint / Tests / Build** | `cd frontend && npm run lint && npm test -- --watch=false && npm run build` | `0` lint errors, `53` files / `491` tests passed, build OK | ✅ **PASS** |
| **Backoffice React Lint / Tests / Build** | `cd backoffice-frontend && npm run lint && npm test -- --run && npm run build` | `0` lint errors, `13` files / `28` tests passed, build OK | ✅ **PASS** |
| **DevSecOps Security & SCA** | `./scripts/security/run-security-scan.sh --quick` + `npm audit --omit=dev --audit-level=high` | `0` secrets leaked, non-root Dockerfiles, `0` high/critical vulns | ✅ **PASS** |
| **Playwright E2E Discovery & Lint** | `cd frontend && npx playwright test --list` | `8` archivos `.spec.ts` / `36` tests (`+5` POMs), `0` `waitForTimeout`/`sleep` | ✅ **LISTED** |
