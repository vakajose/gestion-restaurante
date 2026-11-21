---
title: "Backlog Activo de Ejecución — Sprint 8"
category: "tasks"
sprint: 8
status: "completed"
tags:
  - tasks
  - sprint-backlog
  - sprint-8
  - execution
last_updated: "2026-11-21"
---

# 🚀 Backlog — Sprint 8 (`TASK-801`–`TASK-807`)

> **Estado del Sprint:** `COMPLETADO Y CERTIFICADO (Rama feat/sprint-8)`  
> **Backlog Histórico Sprint 8:** [`sprint_08_backlog.md`](./project/sprints/sprint_08_backlog.md)  
> **Documento Maestro de Planificación:** [`sprint_08_planning.md`](./project/sprints/sprint_08_planning.md)  
> **Histórico Sprint 7:** [`sprint_07_backlog.md`](./project/sprints/sprint_07_backlog.md)  
> **Histórico Cerrado (Sprints 1–8):** [`docs/project/sprints/README.md`](./project/sprints/README.md)  
> ⬅️ **Navegación:** [Product Backlog Vivo](./project/product_backlog/README.md) | [Bóveda de Pruebas](./testing/README.md)

---

## 📋 Reglas Operativas del Sprint 8

1. **Orden Estricto por Olas:** `Ola 0` (Docs/Rama) $\rightarrow$ `Ola 1` (Base Multi-Rubro, Onboarding/Login UX y Menú 2 Niveles) $\rightarrow$ `Ola 2` (Cancelaciones Multi-Rubro y Hardware ESC/POS) $\rightarrow$ `Ola 3` (Guía Spotlight `driver.js` y Wiki In-App) $\rightarrow$ `Ola 4` (OWASP Top 10, E2E y Sync-Always).
2. **Flyway Secuencial (`V30`–`V31`):** `V30` (`TASK-801`: `tenants.business_vertical`), `V31` (`TASK-804`: `user_onboarding_progress`). Nunca modificar `V1`–`V29`.
3. **Diferidos Explícitos:** `PB-024` (`modules.analytics`) y operativa específica de `RETAIL`/`GYM` (`COMING_SOON`) quedan fuera del Sprint 8.
4. **Quality Gates:** `./mvnw test` (incluyendo `RestaurantModularityTests` y `FlywayMigrationTest`), `frontend/` (`npm run lint && npm test -- --watch=false && npm run build`), `backoffice-frontend/` (`npm run lint && npm test -- --run && npm run build`), `./scripts/security/run-security-scan.sh --quick` y E2E Playwright POM. Prohibido `git push` autónomo.

---

## 🌊 Ola 1 — Cimientos Multi-Rubro, Desacoplamiento Final, Auth/Onboarding UX y Menú 2 Niveles

- [x] **TASK-801 [ARQ/FUNC] [BACKEND/NAV] [CO-DISEÑO] (`PB-072`):**
  - Migración `V30` (`business_vertical` default `RESTAURANT`), catálogo de perfiles (`RESTAURANT` activo; `RETAIL` y `GYM` como `COMING_SOON`), endpoints `/api/v1/public/verticals` y `/api/v1/company/vertical-profile`, onboarding ligero (`branch`, `fullName`, `email` opcionales/inferidos) y menú diario de ejemplo en plantillas de Restaurante.
  - Cierre de inversión `inventory ↔ catalog` mediante `ConsumptionResolverPort` en `core.inventory.api` (eliminando `CatalogPublicApi` y DTOs de restaurante en `KardexService`).
  - Frontend: `VerticalProfileService`, `NavigationRegistryService` declarativo de 2 niveles (RBAC + Plantilla, acordeón en escritorio y popover en Mini-Rail `76px`), selector vertical en Backoffice (`TenantsPage`) y sincronización `?tab=` en Catálogo e Inventario preservando todos los `data-testid`.
- [x] **TASK-807 [AUTH/ONBOARDING] [UI/UX] [CO-DISEÑO] (`PB-083`):**
  - Asset atmosférico generado en `frontend/public/assets/auth-hero-bg.jpg` y `AuthShellComponent` Split-Screen (imagen izquierda con degradado izquierda $\rightarrow$ derecha hacia superficie plana derecha, marca/título/invitación izquierda, formulario amplio derecha, temas claro/oscuro).
  - Rediseño de `OnboardingComponent` (3 pasos animados, slug inferido en label editable con ayuda *"¿Qué es esto?"*, modal animado confirmar contraseña, selector rubro con `RESTAURANT` activo + `RETAIL`/`GYM` *Próximamente*, plantillas sin checkbox redundante, modal resumen animado + mini carga + bienvenida $\rightarrow$ `/pos`) y `LoginComponent` (label de empresa al detectar slug o input editable en dispositivo nuevo + CTA *"Registra tu Empresa Gratis"*), más enrutamiento raíz inteligente (`entryRedirectGuard`: `slug` / `localStorage` $\rightarrow$ `/auth/login`, si no $\rightarrow$ `/onboarding`).

---

## 🌊 Ola 2 — Cancelaciones Multi-Rubro y Hardware Térmico ESC/POS

- [x] **TASK-802 [POS/INVENTORY] [ARQ] (`PB-076`):** Generalizado flujo de cancelación, devolución y descarte mediante políticas desacopladas por vertical (`KITCHEN_PREP_CHECK`, `RESTOCK_OR_DAMAGE`, `NO_PHYSICAL_IMPACT`) en backend (`OrderCancelledEvent` + estrategias en `inventory`) y POS UI (`CashControlComponent`).
- [x] **TASK-803 [REPORTING/POS] [HARDWARE] (`PB-008`):** Implementado `EscPosEncoderService` (`58mm`/`80mm`), `ThermalPrinterService` multiplataforma (`BROWSER_IFRAME`, `WEB_BLUETOOTH`, `WEB_USB_SERIAL`, `NETWORK_TCP`), endpoint backend `POST /api/v1/reporting/print/tcp` con protección anti-SSRF estricta y UI de configuración + ticket de prueba en `/settings/reporting`.

---

## 🌊 Ola 3 — Guía Inicial Spotlight (`driver.js`) y Wiki In-App

- [x] **TASK-804 [ONBOARDING/UX] [ERP] (`PB-049`):** Instalado `driver.js` (`^1.14.0`), creada migración `V31__onboarding_guide_progress.sql` + API `GET/PUT /api/v1/company/onboarding-guide`, `GuidedSpotlightService` (Zoneless-safe, temas claro/oscuro, salida *"Quitar guía visual / Solo leer"*) y Side Panel persistente (`ProductTourComponent`) con **Paso 0** `/t/:slug`, hitos A–D adaptados al rubro y botón *"Mostrarme en pantalla"*.
- [x] **TASK-805 [DOCS/UX] [ERP/BACKOFFICE] (`PB-062`):** Implementado renderizador Markdown AST seguro sin XSS (`parseWikiMarkdown`), Wiki navegable por módulo/rol/plantilla en ERP (`/help/wiki`) y manual equivalente en Backoffice (`/platform/wiki`).

---

## 🌊 Ola 4 — Auditoría OWASP Top 10, E2E y Cierre Documental

- [x] **TASK-806 [SEC/QA/DOCS] [ALL] (`PB-058`):** Ejecutada auditoría OWASP Top 10 (DevSecOps `--quick`, SpotBugs `0` bugs, `npm audit` `0` vulns, pruebas anti-IDOR/SSRF/XSS/RBAC, acta [`docs/security/owasp_sprint8_audit.md`](./security/owasp_sprint8_audit.md)), ampliado E2E Playwright POM (`sprint8-multivertical.spec.ts` sin `waitForTimeout`/`sleep`), certificados Quality Gates (`264` backend, `53`/`491` ERP frontend, `13`/`28` Backoffice) y sincronizados `sprint_08_backlog.md`, `product_backlog/`, `docs/sdd/` e `inventario_de_pruebas.md`.
