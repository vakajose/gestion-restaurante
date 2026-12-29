---
title: "Sprint 8 Planning: Arquitectura Multi-Rubro Base, Onboarding/Login UX Split-Screen, Menú 2 Niveles, ESC/POS, Guía Spotlight, Wiki y OWASP"
category: "sprints"
sprint: 8
status: "completed"
tags:
  - sprints
  - planning
  - sprint-8
  - multi-vertical
  - onboarding-ux
  - hardware
  - spotlight-guide
  - security
last_updated: "2026-11-21"
---

# 🏁 Sprint 8 Planning — Arquitectura Multi-Rubro Base, Onboarding/Login UX, Hardware Térmico, Guía Spotlight, Wiki y Auditoría Pre-Release

> **Estado del Sprint:** `COMPLETADO Y CERTIFICADO (Ver cierre en sprint_08_backlog.md)`  
> **Backlog Cerrado Sprint 8:** [`sprint_08_backlog.md`](./sprint_08_backlog.md)  
> **Sprint Previo:** [`sprint_07_backlog.md`](./sprint_07_backlog.md)  
> **Backlog Activo de Ejecución:** [`docs/tasks.md`](../../tasks.md)  
> **Objetivo del Sprint:** Consolidar las bases agnósticas del Sprint 7 habilitando el perfil de vertical (`VerticalProfile` con **Restaurante** activo y **Retail/Gym** como `COMING_SOON`), cerrar la inversión de dependencia `inventory ↔ catalog`, renovar de cero la experiencia Split-Screen de **Onboarding y Login (`PB-083`)**, desplegar el **Menú Lateral Declarativo de 2 niveles**, generalizar cancelaciones (`PB-076`), habilitar **Impresión Térmica ESC/POS (`PB-008`)**, entregar la **Guía Inicial en Side Panel + Spotlight `driver.js` (`PB-049`)** y **Wiki In-App (`PB-062`)**, y certificar la **Auditoría OWASP Top 10 (`PB-058`)** previa al release en Staging y Producción.

---

## 📋 Mapa de Tareas Planificadas — Sprint 8 (`TASK-801`–`TASK-813`)

| Ola | Tarea | PB Origen | Prioridad | Flyway | Alcance Principal |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **1 (A/C)** | **TASK-801** | `PB-072` | `P1 - Alta` | `V30` | **Arquitectura Base Multi-Rubro (`VerticalProfile`), Desacoplamiento Final `Inventory ↔ Catalog` y Menú Lateral 2 Niveles:** `business_vertical` en `tenants` (`RESTAURANT` activo; `RETAIL`/`GYM` como `COMING_SOON`), onboarding ligero opcional, menú de ejemplo en plantillas, `ConsumptionResolverPort` en `core.inventory.api`, y `NavigationRegistryService` (RBAC + Plantilla, acordeón + popover Mini-Rail). |
| **1 (B)** | **TASK-807** | `PB-083` | `P1 - Alta` | — | **Rediseño Split-Screen Unificado de Onboarding (3 Pasos) y Login:** imagen atmosférica generada al lado izquierdo con degradado izquierda $\rightarrow$ derecha, marca/título/invitación izquierda, formulario amplio derecha, animaciones entre vistas/modales, slug auto-inferido editable + ayuda, modal confirmación contraseña, selector rubro y plantillas sin checkbox redundante. |
| **2 (A)** | **TASK-802** | `PB-076` | `P2 - Media` | — | **Cancelación, Devolución y Descarte Multi-Rubro:** políticas desacopladas (`KITCHEN_PREP_CHECK`, `RESTOCK_OR_DAMAGE`, `NO_PHYSICAL_IMPACT`) en `pos`/`inventory` respetando el perfil de vertical activa. |
| **2 (B)** | **TASK-803** | `PB-008` | `P2 - Media` | — | **Impresión Directa Multiplataforma y Hardware Térmico:** encoder ESC/POS (`58mm`/`80mm`), soporte `BROWSER_IFRAME`, `WEB_BLUETOOTH`, `WEB_USB_SERIAL` y `NETWORK_TCP` (con protección anti-SSRF estricta) sobre plantillas de `PB-075`. |
| **3 (A)** | **TASK-804** | `PB-049` | `P1 - Alta` | `V31` | **Guía Inicial Interactiva en Side Panel + Spotlight (`driver.js`):** persistencia backend/offline, **Paso 0** (`/t/:slug` y acceso directo), checklist adaptado a plantilla y botón *"Mostrarme en pantalla"* con resaltado visual paso a paso y salida a *"Solo leer"*. |
| **3 (B)** | **TASK-805** | `PB-062` | `P1 - Alta` | — | **Wiki / Manual Web Integrado en la Aplicación:** parser Markdown seguro sin XSS, documentación navegable por módulo/rol/rubro en ERP (`/help/wiki`) y Backoffice (`/platform/wiki`). |
| **4** | **TASK-806** | `PB-058` | `P1 - Alta` | — | **Auditoría Integral OWASP Top 10, E2E Playwright y Certificación Pre-Release:** escaneo SAST/DAST/DevSecOps, pruebas anti-IDOR/SSRF/XSS/RBAC, specs E2E POM, Quality Gates completos y sincronización documental. |
| **1C (A)** | **TASK-808** | UAT-S8 | `P1 - Alta` | — | **Onboarding Inline sin Modales, Animaciones CSS Globales y Combos 2 Cols + Auto-Precio:** revelación inline de confirmación de contraseña y resumen final, utilidades CSS livianas y grid 2 columnas en creador de combos con auto-suma cuando `basePrice == 0`. |
| **1C (B)** | **TASK-809** | UAT-S8 | `P1 - Alta` | — | **Componente `<app-searchable-select>` Reutilizable:** búsqueda instantánea por SKU/código y nombre aplicada a Kardex, Carga Múltiple en lote, Catálogo y Menús. |
| **1C (C)** | **TASK-813** | UAT-S8 | `P1 - Alta` | — | **Limpieza POS 3 Puntos, Reglas de Precios en Catálogo, Renombramiento de Menú y Branding Shell + Footer:** retirar menú 3 puntos en POS, mover gestor de Reglas a Catálogo (`?tab=rules`), renombrar `Gestión de Sucursal` $\rightarrow$ `Gestión del Restaurante`, nombre del restaurante en header sidebar y footer discreto global con soporte plataforma. |
| **2C (A)** | **TASK-811** | UAT-S8 | `P1 - Alta` | `V32` | **Categoría `General` Obligatoria, Menús Multi-Día Limpios y N-Menús Compatibles:** categoría `General` invariante, retiro de `Modalidad de Cobro`/`Precio Paquete`/`Vender suelto`, filtro por categoría real, múltiples días predeterminados con color, N menús compatibles por Jornada con bloqueo de conflictos por ID y `overridePrice` verificado en POS/checkout. |
| **2C (B)** | **TASK-812** | UAT-S8 | `P1 - Alta` | — | **Jornadas de Sucursal en Finanzas (`/finance`), Parámetro y Cuadre Consolidado:** parámetro `finance.auto_open_full_catalog_session`, pestaña Jornadas en `/finance` (apertura/cierre, turnos asociados, validación `0` turnos abiertos y resumen consolidado de cuadre). |
| **3C** | **TASK-810** | UAT-S8 | `P1 - Alta` | — | **Tour Guiado Push-Viewport (`100vh`) y Rediseño Secuencial de Hitos:** panel lateral acoplado desplazando responsivamente Topbar/`<main>`/Footer y nuevos hitos (`Paso 0` + Hitos 1–5 no bloqueantes). |

---

## 🚫 Diferidos Explícitos (Fuera de Sprint 8)
- **`PB-024` / `modules.analytics` (Rentabilidad por producto):** Pospuesto deliberadamente para **Sprint 9** tras el release v2 a Staging.
- **`PB-084` (Jerarquía tonal y contraste en Dark/Light Mode / Combos):** Registrado en backlog como candidato para **Sprint 9**.
- **Flujos operativos específicos de `RETAIL` y `GYM`:** Catalogados como `COMING_SOON` (`enabled = false`); se implementarán en sprints dedicados sin contaminar la plantilla `RESTAURANT`.
- **Bloque multi-sucursal / Web-SEO (`PB-004`, `PB-033`, `PB-005`, `PB-064`–`PB-067`):** Pospuestos para ciclos posteriores.
