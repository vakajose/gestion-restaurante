---
title: "Sprint 9 Planning: Hardening Fundacional (9A ✅) + Design System 60-30-10, POS Agnóstico y Módulo Gimnasio MVP v1 (9B)"
category: "sprints"
sprint: 9
status: "completed"
tags:
  - sprints
  - planning
  - sprint-9
  - hardening
  - caching
  - caffeine
  - security
  - audit
  - gym
  - ux-ui
last_updated: "2026-11-27"
---

# 🚀 Sprint 9 Planning — Hardening Fundacional (9A ✅) + POS Agnóstico, UX/UI 60-30-10 y Gimnasio MVP v1 (9B)

> **Estado del Sprint:** `TRACK 9A COMPLETADO ✅ | TRACK 9B COMPLETADO Y CERTIFICADO ✅ EN feat/sprint-9b-gym`  
> **Especificación Técnica Consolidada (9B):** [`sprint_09b_technical_spec.md`](./sprint_09b_technical_spec.md)  
> **Pack de Prompts Google Stitch (`TASK-906B`):** [`sprint_09b_ux_stitch_prompts.md`](./sprint_09b_ux_stitch_prompts.md)  
> **ADRs Sprint 9:** [ADR-0034](../../adr/0034_selective_caffeine_cache_and_invalidation.md) | [ADR-0035](../../adr/0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md) | [ADR-0036](../../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md) | [ADR-0037](../../adr/0037_design_system_v31_curated_themes_transparent_shell_and_drawers.md) | [ADR-0038](../../adr/0038_agnostic_pos_services_customers_and_cohesive_subscriptions_access.md)  
> **Sprint Previo:** [`sprint_08_backlog.md`](./sprint_08_backlog.md) | **Product Backlog:** [`docs/project/product_backlog/README.md`](../product_backlog/README.md)

---

## 📋 Track 9A — Ingeniería, Hardening, Caché, Seguridad y Auditoría (`TASK-901`–`TASK-905` + `BUG-901` — *✅ Completado y Absorbido*)

> [!NOTE]
> Implementado, verificado y absorbido íntegramente en `feat/sprint-9b-gym` desde `feat/sprint-9a-hardening` (`V33`–`V34`, `ADR-0034`–`ADR-0036`).

| Bloque | Tarea | PB Origen | Prioridad | Alcance Principal y Salvaguardas Acordadas | Estado |
| :---: | :---: | :---: | :---: | :--- | :---: |
| **Paquete 1** | **TASK-901** | [`PB-085`](../product_backlog/01_prioridad_p1_alta.md#pb-085) | `P1 - Alta` | **Hardening Concurrencia, IP Confiable, Headers HTTP y Auditoría AOP:** `GlobalExceptionHandler` mapea `@Version` a `409 Conflict` (`CONCURRENT_MODIFICATION`); `ClientIpResolver` + `server.forward-headers-strategy: framework`; headers Nginx/Caddy repetidos en `location` **sin** restringir cámara ni lectores biométricos/USB en `Permissions-Policy`. | ✅ Completado |
| **Paquete 2** | **TASK-902** | [`PB-086`](../product_backlog/01_prioridad_p1_alta.md#pb-086) | `P1 - Alta` | **Caché Selectivo (`Spring Cache + Caffeine`) y Optimización `existsBy`/`getReferenceById`:** `11` cachés Caffeine con `recordStats()`, invalidación `AFTER_COMMIT` vía `CacheEvictionSupport` (**sin `allEntries = true`** y sin cachear stock/Kardex, cupos de turno o caja). Ver [ADR-0034](../../adr/0034_selective_caffeine_cache_and_invalidation.md). | ✅ Completado |
| **Paquete 3A** | **TASK-903** | [`PB-087`](../product_backlog/01_prioridad_p1_alta.md#pb-087) | `P1 - Alta` | **Sesión Segura (`HttpOnly` Cookie + Access Token en RAM):** `RefreshTokenCookieHelper`, Backoffice solo RAM + `HttpOnly`, ERP Angular sin JWT en `localStorage` con salvaguarda POS offline (`F5` + Dexie) e `IdleTimerService` (`KIOSK_EXEMPT_PERMISSION = 'access:checkin_kiosk'`) + silent refresh keep-alive para Kiosko `GYM`. Ver [ADR-0035](../../adr/0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md). | ✅ Completado |
| **Paquete 3B** | **TASK-904** | [`PB-088`](../product_backlog/01_prioridad_p1_alta.md#pb-088) | `P1 - Alta` | **Rate Limiting Adaptativo Parametrizable en Backoffice:** `AuthRateLimitFilter` + Caffeine protegiendo `/login`, `/refresh`, `/onboarding`, `/check-slug` con `6` parámetros `security.rate_limit.*` (`V33`) editables en caliente desde `PlatformSettingsPage`. Ver [ADR-0036](../../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md). | ✅ Completado |
| **Paquete 3C** | **TASK-905** | [`PB-089`](../product_backlog/01_prioridad_p1_alta.md#pb-089) | `P1 - Alta` | **Módulo `core.audit` Orientado a Eventos y Tabla Particionable:** `TenantAuditEvent` + `ImmediateSecurityAuditEvent` (`REQUIRES_NEW`), migración `V34` (`tenant_audit_logs` `PARTITION BY RANGE (created_at)`) y mantenimiento programado. Ver [ADR-0036](../../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md). | ✅ Completado |
| **Bugfix POS** | **BUG-901** | Reporte UAT POS | `P1 - Alta` | **Modal de Comprobante POS (`pos.component` / `reporting.models`):** selector de papel compacto en `mm`/`Carta` y salida garantizada (`×`, backdrop, `Esc` y botón `Nueva Venta` siempre visible). | ✅ Completado |

---

## 🏋️ Track 9B — Design System 60-30-10, Stitch UX/UI, POS Agnóstico y Gimnasio MVP v1 (`TASK-906A`–`TASK-911` — *Especificado ✅*)

> [!IMPORTANT]
> Diseño visual validado con **Google Stitch** (`TASK-906B` ✅) y arquitectura congelada en [ADR-0037](../../adr/0037_design_system_v31_curated_themes_transparent_shell_and_drawers.md), [ADR-0038](../../adr/0038_agnostic_pos_services_customers_and_cohesive_subscriptions_access.md) y [`sprint_09b_technical_spec.md`](./sprint_09b_technical_spec.md). Listo para iniciar construcción cuando el usuario dé la orden.

| Bloque | Tarea | PB Origen | Prioridad | Alcance Congelado (MVP v1) | Estado |
| :---: | :---: | :---: | :---: | :--- | :---: |
| **Paquete 4A (Design System v3.1)** | **TASK-906A** | [`PB-091`](../product_backlog/01_prioridad_p1_alta.md#pb-091) *(+ `PB-084`)* | `P1 - Alta` | **4 Temas Curados `60-30-10`, Shell Transparente, Mini-Rail Etiquetado y `<app-drawer>`:** `tecton-light`/`tecton-dark` + `forest-light`/`forest-dark` (3 niveles perceptibles en todos los contenedores), botones `🎨` + `🌙/☀️`, Topbar transparente transversal (perfil queda abajo-izquierda del Sidebar), Mini-Rail `76px` con `shortLabel`, Sidebars absolutos excluyentes (`100vh`), `<app-drawer>` relativo con cambio en vivo en vista y guard de cambios sin guardar en edición, e iconografía 100% SVG offline. Ver [ADR-0037](../../adr/0037_design_system_v31_curated_themes_transparent_shell_and_drawers.md). | ✅ Completado |
| **Paquete 4B (Stitch UX/UI)** | **TASK-906B** | [`PB-091`](../product_backlog/01_prioridad_p1_alta.md#pb-091) | `P1 - Alta` | **Prototipado UX/UI en Google Stitch (4 Pantallas Estrella):** completado y auditado sobre POS Universal de 3 vistas *in-place*, Socios + Drawer, Planes + Drawer `N:M` y Kiosco `/gym/kiosk`. Ver [`sprint_09b_ux_stitch_prompts.md`](./sprint_09b_ux_stitch_prompts.md). | ✅ Completado |
| **Paquete 5 (POS Core)** | **TASK-907** | [`PB-092`](../product_backlog/01_prioridad_p1_alta.md#pb-092) | `P1 - Alta` | **POS y Catálogo Agnósticos (`V35`, Base Retail + Servicios, 100% Retrocompatible):** solo `dishes.item_type` (`PHYSICAL_PRODUCT` \| `SERVICE`) y `orders.customer_id` lógico (**cero columnas/metadata de suscripción en `order_items`**); parametrización `pos.order_mode_visibility` + `pos.enabled_order_modes`; POS sin `h1` en Topbar, panel derecho de 3 vistas *in-place* (doble selector de método de pago sincronizado, presets efectivo/vuelto), combos/descuentos/reglas de precios genéricos y Dexie offline intacto. Ver [ADR-0038](../../adr/0038_agnostic_pos_services_customers_and_cohesive_subscriptions_access.md). | ✅ Completado |
| **Paquete 6 (CRM)** | **TASK-908** | [`PB-093`](../product_backlog/01_prioridad_p1_alta.md#pb-093) | `P1 - Alta` | **Módulo `modules.customers` (`V36`):** tabla transversal `customers` (CI/NIT, foto `/uploads/customers/**`, teléfono, estado) + extensión 1:1 `customer_fitness_profiles` (contacto emergencia, notas médicas, apto médico) + `CustomerCreatedEvent`; bloque visual *Seguimiento Fitness (Peso/Altura/Objetivo)* como tarjeta deshabilitada *"Próximamente"* (`PB-097`). | ✅ Completado |
| **Paquete 7 (Suscripciones)** | **TASK-909** | [`PB-094`](../product_backlog/01_prioridad_p1_alta.md#pb-094) | `P1 - Alta` | **Módulo `modules.subscriptions` — Planes, Triggers `N:M` y Vigencias (`V37`):** `membership_plans`, `membership_plan_triggers` (`CATALOG_ITEM` \| `CUSTOMER_ONBOARDING` sin colisión con `backoffice.subscription_plans` ni FKs cruzadas), `customer_subscriptions` (`@Version`, multi-plan, Patrón State, inicio diferido ajustable si `used_count == 0`), `subscription_freezes` (prorroga `end_date`), y anulación `CANCELLED` parametrizable. | ✅ Completado |
| **Paquete 8 (Asistencia en `subscriptions`)** | **TASK-910** | [`PB-095`](../product_backlog/01_prioridad_p1_alta.md#pb-095) | `P1 - Alta` | **Control de Acceso Cohesionado en `modules.subscriptions` (`V37`):** `access_credentials` (`1:N`: QR Digital hoy; listo para huellas/RFID) + `attendance_logs` en transacción ACID local. Motor **Chain + Specification + Strategy** + SSE (`fetch` streaming) hacia **Sidebar Vivo Push-Viewport (`100vh`)**, Vista Recepción y **Kiosco `/gym/kiosk`** (con botón discreto **Cerrar sesión** y contingencia `OFFLINE_OPTIMISTIC` en Dexie v5). | ✅ Completado |
| **Paquete 9 (Vertical GYM)** | **TASK-911** | [`PB-096`](../product_backlog/01_prioridad_p1_alta.md#pb-096) | `P1 - Alta` | **Activación Plantilla `GYM`, Menú Dinámico, Onboarding Fitness, Manuales `/diagram-design` y Wiki:** activar `BusinessVertical.GYM` (Backend + ERP + Backoffice), capabilities en `VerticalCapabilitiesDto` y `NavigationRegistryService`, presets `GYM_STANDARD`, manuales con diagramas Tecton SVG verificados en Wiki In-App, POM E2E y cierre SDD. | ✅ Completado |
| **Paquete 10 (Rubros & Menús Dinámicos)** | **TASK-912** | Mejora Inmediata UX/Backoffice (`V38`) | `P1 - Alta` | **Gestión Dinámica de Rubros de Negocio y Constructor de Menú de 2 Niveles:** tabla `vertical_profiles` (`V38`), contratos `.api` + `BackofficeVerticalController` (`/api/v1/backoffice/verticals`), página `/platform/verticals` (`VerticalsPage.tsx`) para editar títulos, orden, agrupación de 2 niveles, visibilidad y reset por rubro, consumido en vivo por `NavigationRegistryService` en ERP. | ✅ Completado |
| **Paquete 11 (Sesión & Buscadores Backoffice)** | **TASK-913** | Estabilidad Auth + UX Backoffice | `P1 - Alta` | **Refresh Token Cookie Same-Origin, Keep-Alive por Actividad y Buscadores en Configuración:** proxy `/api/*` same-origin en Caddy (`testing-local` + `staging.caddy.template`) para garantizar envío de cookie `HttpOnly` `bo_refresh_token`; renovación proactiva silenciosa mientras hay actividad y modal de advertencia por inactividad en `AuthProvider` + `AppLayout`; buscadores y filtros en `PlatformSettingsPage` y `VerticalsPage`. | ✅ Completado |
| **Paquete 12 (Programas, Recursos & Overrides)** | **TASK-914** | Co-Diseño ER (`V39`) | `P1 - Alta` | **Catálogo de Programas/Rutas, Recursos, Overrides por Tenant, CRM Base y Pestañas=N2:** tablas relacionales `system_programs`, `program_permissions`, `vertical_programs`, `tenant_program_overrides` (`GRANT`/`REVOKE`) + `tenant_menu_overrides` (`JSONB` Copy-on-Write), retiro de `capabilities`, Selector Visual de Iconos SVG (solo Nivel 1), desacople `/customers` (CRM base) + `/subscriptions/*`, y pestañas de `/catalog` e `/inventory` sincronizadas con Nivel 2 del menú. | ✅ Completado |
| **Bugfix Catálogo** | **BUG-902** | Reporte UAT Gimnasio | `P1 - Alta` | **Duplicación de "Carta Completa" en Tenants Nuevos:** corregir creación duplicada en `DailyMenuServiceImpl.ensureAndSyncFullCatalogMenuEntity` (`branch_id=NULL` vs `branch_id` + índice único parcial). | ✅ Completado |
| **Paquete 13 (Reconceptualización Catálogo)** | **TASK-915** | Estudio Dominio Catálogo | `P1 - Alta` | **Vendibles (`Productos/Servicios`), Materias Primas, Flujo Bidireccional Opcional, Filtro Universal y Complementos:** renombrar UI a `Productos/Servicios` y `Materias Primas` (stock/alerta en vivo desde Inventario); alta bidireccional opcional condicionada a acceso a Inventario (1-clic desde Catálogo y por fila/lote en carga masiva: `Solo Inventario` \| `Vendible Directo` \| `Materia Prima`); Filtro Universal de Vendibles; botón `¿Qué es esto?` + selector Kardex (Materia Prima vs Producto Directo) en Complementos; Disparadores aplicables a cualquier Vendible. | ✅ Completado |
| **Paquete 14 (Listas de Venta ACL)** | **TASK-916** | [`PB-092`](../product_backlog/01_prioridad_p1_alta.md#pb-092) / `V40` | `P1 - Alta` | **Listas de Venta (`INCLUDE` / `EXCLUDE` Declarativo + Armado en Lote):** concepto genérico `Lista de Ventas` (alias `Menús` en Restaurante), modo inclusión/exclusión estilo ACL sin materialización masiva, selección por Categoría o Tipado heredando precio/stock real, y cupo/precio especial solo a nivel ítem individual en `INCLUDE`. | ✅ Completado |
| **Paquete 15 (Wiki Usuario Final + UI)** | **TASK-917** | Mejora Manuales / Stitch | `P1 - Alta` | **Reformulación de Wiki y Manuales para Usuario Final + Pulido Visual Stitch:** reescribir contenidos del Wiki orientados a flujos de caso de uso reales (hacer venta, arqueo, control de caja, etc.) sin referencias técnicas de código, y renovar interfaz Wiki/detalles visuales de cierre Sprint 9. | ✅ Completado |
| **Paquete 16 (POS Agnóstico UI)** | **TASK-914B** | Generalización POS / Caja | `P1 - Alta` | **Etiquetas Genéricas / Multi-Rubro en POS, Control de Caja y Finanzas:** reemplazar textos fijos de restaurante (*"Comanda"*, *"Plato"*) por términos genéricos (*"Pedido"*, *"Venta"*, *"Detalle"*). | ✅ Completado |
| **Paquete 17 (Pulido UX Stitch)** | **TASK-918** | Ajustes Visuales Stitch | `P1 - Alta` | **Pulido UX Shell & Flujos Stitch:** Topbar transparente con botones flotantes independientes + píldora de turno; retiro de barra superior en POS; Drawer relativo push-container en Socios/Planes; mini-detalle en Cobrar Pedido POS; selector compacto de plantilla en Caja; Kiosco en nueva pestaña con icono `external-link`; Footer visible en POS sin scroll innecesario. | ✅ Completado |
| **Paquete 18 (Auditoría Agnóstica Integral)** | **TASK-919** | Limpieza Multi-Rubro | `P1 - Alta` | **Auditoría integral de componentes ERP/Backoffice:** erradicar cualquier vestigio restante de referencias directas a restaurante (*"Plato"*, *"Comanda"*, *"Cocina"*, *"Receta"*, *"Mesero"*) unificándolos bajo terminología agnóstica o etiquetas dinámicas del rubro. | ✅ Completado |

---

## ⏳ Diferidos Explícitos a Sprint 10+ / Backlog P1–P3

- **Prioridad Apertura Sprint 10 — Estudio y Reestructuración del Módulo de Inventario:** análisis profundo independiente de Inventario (lotes, compras, costos, materias primas, venta directa y preparación para activos fijos).
- **Sprint 10 — Caché de Menús y Permisos/Programas (`SPRINT-10-CACHE`):** caché en backend por `tenantId` / `verticalCode` (con invalidación explícita al actualizar plantillas, overrides `GRANT`/`REVOKE`, menús Copy-on-Write o roles) + revalidación ligera en ERP para acelerar la carga inicial y navegación.

- **[`PB-024`](../product_backlog/01_prioridad_p1_alta.md#pb-024) (`P1`):** Panel de analítica, métricas de negocio y rentabilidad neta (`modules.analytics`) — movido a **Sprint 10** sobre el Design System 60-30-10 y Stitch.
- **[`PB-090`](../product_backlog/02_prioridad_p2_media.md#pb-090) (`P2`):** Idempotencia transversal (`Idempotency-Key`) en caja, inventario y pagos de suscripción.
- **[`PB-097`](../product_backlog/02_prioridad_p2_media.md#pb-097) (`P2`):** Módulo de Control y Seguimiento Fitness de Socios (peso, medidas antropométricas y avances sobre `customer_fitness_profiles`).
- **[`PB-098`](../product_backlog/02_prioridad_p2_media.md#pb-098) (`P2`):** Evolución a PWA Completa (Service Worker, App-Shell y sincronización offline de alto volumen sobre Dexie.js).
- **Acceso Nivel 2 (Hardware Externo):** Lectores de código de barras/QR USB (HID), lectores biométricos de huella (múltiples huellas en `access_credentials`) y molinetes/torniquetes IP.
- **Acceso NFC Móvil / Tarjetas NFC:** Tarjetas físicas MIFARE/NTAG con lector USB HID vs NFC móvil.
- **Gestión Avanzada Fitness (Fase 2):** Reserva de cupos en clases grupales, rutinas/entrenadores y portal self-service del socio.
