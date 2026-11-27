---
title: "Sprint 9 Planning (Borrador Vivo): Hardening, Caché Caffeine, Seguridad, Auditoría, POS Agnóstico y Módulo Gimnasio MVP v1"
category: "sprints"
sprint: 9
status: "planned"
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

# 🚀 Sprint 9 Planning — Hardening Fundacional (9A) + POS Agnóstico, UX/UI 60-30-10 y Gimnasio MVP v1 (9B)

> **Estado del Sprint:** `TRACK 9A COMPLETADO ✅ (feat/sprint-9a-hardening) | TRACK 9B EN CO-DISEÑO ACTIVO (Fase 1 → Fase 2)`  
> **Sprint Previo:** [`sprint_08_backlog.md`](./sprint_08_backlog.md)  
> **Product Backlog:** [`docs/project/product_backlog/README.md`](../product_backlog/README.md)  
> **Estrategia de Ejecución:** El Sprint 9 se divide operativamente en **dos tracks paralelos/secuenciales** en hilos dedicados:
> - **Track 9A (`TASK-901`–`TASK-905`):** Bloque de ingeniería, hardening, caché Caffeine ([ADR-0034](../../adr/0034_selective_caffeine_cache_and_invalidation.md)), sesión `HttpOnly` (Kiosko/POS-safe, [ADR-0035](../../adr/0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md)), rate limiting y `core.audit` particionable ([ADR-0036](../../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md), `V33`–`V34`). **Completado y verificado en rama `feat/sprint-9a-hardening`.**
> - **Track 9B (`TASK-906`–`TASK-911`):** Evolución del Sistema de Diseño (**paletas 60-30-10** + **Google Stitch**), generalización agnóstica del POS/Catálogo y **Módulo Gimnasio MVP v1** con motores configurables por parámetros de sistema *(reserva `V35+`)*.

---

## 📋 Track 9A — Ingeniería, Hardening, Caché, Seguridad y Auditoría (`TASK-901`–`TASK-905` — *✅ Completado*)

> [!NOTE]
> Este bloque de calidad de vida, rendimiento y seguridad ya fue implementado y verificado tomando en cuenta las necesidades del módulo `GYM` (cámara web libre en `Permissions-Policy`, sesión persistente para Kiosko y `@Version` para concurrencia de cupos/sesiones).

| Bloque | Tarea | PB Origen | Prioridad | Alcance Principal y Salvaguardas Acordadas | Estado |
| :---: | :---: | :---: | :---: | :--- | :---: |
| **Paquete 1** | **TASK-901** | [`PB-085`](../product_backlog/01_prioridad_p1_alta.md#pb-085) | `P1 - Alta` | **Hardening Concurrencia, IP Confiable, Headers HTTP y Auditoría AOP:** `GlobalExceptionHandler` mapea `OptimisticLockingFailureException`/`ObjectOptimisticLockingFailureException`/`OptimisticLockException` (`@Version`) a `409 Conflict` (`CONCURRENT_MODIFICATION`); `ClientIpResolver` + `server.forward-headers-strategy: framework`; headers Nginx/Caddy repetidos en `location` **sin** restringir cámara ni lectores biométricos/USB en `Permissions-Policy`. | ✅ Completado |
| **Paquete 2** | **TASK-902** | [`PB-086`](../product_backlog/01_prioridad_p1_alta.md#pb-086) | `P1 - Alta` | **Caché Selectivo (`Spring Cache + Caffeine`) y Optimización `existsBy`/`getReferenceById`:** migrados `ParameterCacheService`, `PlatformSettingsServiceImpl` y `TenantEntitlementServiceImpl` a Caffeine (`11` cachés con `recordStats()`); cacheados `BranchOwnershipCacheService`, `TenantConfigServiceImpl`, `BranchConfigServiceImpl`, `RolePermissionService` y lecturas base de catálogo con invalidación `AFTER_COMMIT` vía `CacheEvictionSupport` (**sin `allEntries = true`** y sin cachear stock/Kardex, cupos de turno o caja). Ver [ADR-0034](../../adr/0034_selective_caffeine_cache_and_invalidation.md). | ✅ Completado |
| **Paquete 3A** | **TASK-903** | [`PB-087`](../product_backlog/01_prioridad_p1_alta.md#pb-087) | `P1 - Alta` | **Sesión Segura (`HttpOnly` Cookie + Access Token en RAM):** `RefreshTokenCookieHelper` en Backend; RAM + `HttpOnly` completo en Backoffice (`tokenStorage.ts`, `httpClient.ts`); ERP Angular con Access Token en Signal RAM, `0` JWT en `localStorage`, marcador `AUTH_OFFLINE_SESSION_KEY` para recarga `F5` POS offline (`status === 0` + Dexie) y `IdleTimerService` (`KIOSK_EXEMPT_PERMISSION = 'access:checkin_kiosk'`) + silent refresh keep-alive para Kiosko `GYM`. Ver [ADR-0035](../../adr/0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md). | ✅ Completado |
| **Paquete 3B** | **TASK-904** | [`PB-088`](../product_backlog/01_prioridad_p1_alta.md#pb-088) | `P1 - Alta` | **Rate Limiting Adaptativo Parametrizable en Backoffice:** `AuthRateLimitFilter` + `RateLimiterPort` + `CaffeineRateLimiterAdapter` protegiendo `/login`, `/refresh`, `/onboarding`, `/check-slug` con clave compuesta `(IP + identificador/tenant)` + umbral por IP, `429` (`ProblemDetail` + `Retry-After`), `6` parámetros `security.rate_limit.*` (`V33`) editables en caliente desde `PlatformSettingsPage` + fallback `application.yml`. Ver [ADR-0036](../../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md). | ✅ Completado |
| **Paquete 3C** | **TASK-905** | [`PB-089`](../product_backlog/01_prioridad_p1_alta.md#pb-089) | `P1 - Alta` | **Módulo `core.audit` Orientado a Eventos y Tabla Particionable:** `TenantAuditEvent` (`@ApplicationModuleListener` + `@Async`) e `ImmediateSecurityAuditEvent` (`@EventListener @Async` + `REQUIRES_NEW` vía `TenantAuditWriter`), migración `V34` (`tenant_audit_logs` `PARTITION BY RANGE (created_at)`) y mantenimiento programado `TenantAuditPartitionMaintenanceService` (`@EnableScheduling`). Ver [ADR-0036](../../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md). | ✅ Completado |
| **Bugfix POS** | **BUG-901** | Reporte UAT POS | `P1 - Alta` | **Modal de Comprobante POS (`pos.component` / `reporting.models`):** compactado selector de papel mostrando únicamente formato corto en `mm` / `Carta` (desambiguado por estilo solo en colisión y nombre completo en `title`), evitando desborde horizontal del pie y agregando salida explícita con botón superior `×` (`close-ticket-x-btn`), clic en backdrop (`aria-hidden`), tecla `Esc` y botón `Nueva Venta` (`close-ticket-btn`) siempre visible (`shrink-0`). | ✅ Completado |

---

## 🏋️ Track 9B — Design System 60-30-10, Stitch UX/UI, POS Agnóstico y Gimnasio MVP v1 (`TASK-906`–`TASK-911`, *En Co-Diseño*)

> [!IMPORTANT]
> **Regla de Co-Diseño SDD (ADR-0007):** Ningún ADR, esquema Flyway (`V33+`) o contrato `.api` de este track se congela sin validación explícita del usuario. Las pantallas clave del módulo `GYM` se diseñan primero con **Google Stitch** usando los tokens globales **60-30-10** del Design System v3.1.

| Bloque | Tarea | PB Origen | Prioridad | Alcance Acordado / En Co-Diseño (MVP v1) |
| :---: | :---: | :---: | :---: | :--- |
| **Paquete 4A (Temas 60-30-10)** | **TASK-906A** | [`PB-091`](../product_backlog/01_prioridad_p1_alta.md#pb-091) *(+ `PB-084`)* | `P1 - Alta` | **Tokens Globales 60-30-10 y Design System v3.1 (Transversal a toda la App):** evolucionar `frontend/src/styles.css` + `tailwind.config.js` + UI Kit agregando jerarquía explícita **60% superficie neutra** (`--bg-canvas`, `--bg-surface`, `--bg-surface-muted`), **30% marca/estructura** (`--color-primary`, `--color-secondary`) y **10% acento de alto contraste** (`--color-accent` por tema `data-brand`), más tipografía base más legible, `<app-drawer>` (*Slide-Over* en vez de modales sobrecargados), micro-animaciones fluidas y contraste Dark/Light (`PB-084`). |
| **Paquete 4B (Stitch UX/UI)** | **TASK-906B** | [`PB-091`](../product_backlog/01_prioridad_p1_alta.md#pb-091) | `P1 - Alta` | **Prototipado UX/UI con Google Stitch (Pantallas Estrella `GYM`):** redactar prompts alineados a tokens v3.1, iterar en Google Stitch y validar antes de programar las 4 pantallas clave: **(1)** Vista Recepción / Sidebar Vivo Global, **(2)** Kiosko de Marcación `/gym/kiosk`, **(3)** Ficha de Socio + Carnet QR Digital y **(4)** Gestor de Planes y Suscripciones. |
| **Paquete 5 (POS Core)** | **TASK-907** | [`PB-092`](../product_backlog/01_prioridad_p1_alta.md#pb-092) | `P1 - Alta` | **POS y Catálogo Agnósticos (Productos + Servicios, 100% Retrocompatible):** cablear `VerticalProfileService` en `pos.component` y `catalog.component` para aislar controles gastronómicos (`hasServiceModalities`, `hasKitchenComanda`, `hasDailyMenus`, `hasModifiers`, `hasRecipes`); añadir `item_type` (`PHYSICAL_PRODUCT` \| `SERVICE` \| `SUBSCRIPTION_PLAN`) y `customer_id` + metadatos de inicio opcional (`requestedStartDate`) en `Order` / `OrderPaidEvent` / `OrderCancelledEvent` preservando Dexie offline y toda la suite Restaurante. |
| **Paquete 6 (CRM)** | **TASK-908** | [`PB-093`](../product_backlog/01_prioridad_p1_alta.md#pb-093) | `P1 - Alta` | **Módulo `modules.customers` (Socios / Clientes y Carnet QR Digital):** ficha completa multi-tenant con CI único indexado, foto (recorte WebP existente), WhatsApp/contacto emergencia, notas médicas básicas y emisión automática de **Carnet QR Digital** (token opaco/firmado, descargable/compartible). |
| **Paquete 7 (Suscripciones)** | **TASK-909** | [`PB-094`](../product_backlog/01_prioridad_p1_alta.md#pb-094) | `P1 - Alta` | **Módulo `modules.subscriptions` (Motor Flexible de Planes y Reglas):** planes por duración o sesiones, **multi-plan simultáneo**, alcance sede única vs multi-sucursal, horarios/días y límite diario, congelamiento (*freeze*). **Reglas configurables vía `SystemParameter` + Strategy Pattern:** (a) inicio de renovación por defecto `QUEUE_AFTER_CURRENT` con soporte nativo para inicio diferido/pospuesto por el cliente (`DEFERRED_DATE` / `IMMEDIATE`), y (b) anulación POS (`OrderCancelledEvent`) sin borrado físico (siempre estado `CANCELLED` auditable): automática si `usedCount == 0`, y sujeta a política parametrizable (`REQUIRE_ADMIN_AUTH` con motor de autorizaciones existente vs `BLOCK_USED_CANCELLATION`) si `usedCount > 0`. |
| **Paquete 8 (Asistencia)** | **TASK-910** | [`PB-095`](../product_backlog/01_prioridad_p1_alta.md#pb-095) | `P1 - Alta` | **Módulo `modules.access_control` (Marcación Nivel 1 CI + QR Cámara, Vista Recepción, Sidebar Vivo Global SSE y Kiosko):** motor de reglas en tiempo real persistiendo todo en BD (`attendance_logs`) y emitiendo `AccessCheckInRecordedEvent` hacia un **broadcaster SSE (Server-Sent Events)** Modulith-safe. UI en 3 superficies: **(1)** Vista completa de Recepción/Asistencias, **(2)** **Sidebar Vivo transversal y opcional** (toggle por usuario para cualquier rol con permiso `access:live_feed` — cajero, admin en escritorio o móvil), y **(3)** **Terminal Kiosko `/gym/kiosk`** con permiso mínimo `access:checkin_kiosk` (compatible con `TASK-903`). |
| **Paquete 9 (Vertical GYM)** | **TASK-911** | [`PB-096`](../product_backlog/01_prioridad_p1_alta.md#pb-096) | `P1 - Alta` | **Activación Plantilla `GYM`, Menú Dinámico, Onboarding Fitness y Quick Wins MVP v1:** activar `BusinessVertical.GYM` (`enabled=true`), nuevas capabilities en `VerticalCapabilitiesDto` y `NavigationRegistryService`, presets de Onboarding Gimnasio, y *Quick Wins*: alertas de membresías por vencer (3–5 días) con renovación 1-clic / recordatorio WhatsApp (`wa.me`), venta exprés de Pase Diario y contador de ingresos del día. |

---

## 🧭 Estrategia de Ejecución Paralela (Track 9A + Track 9B)

- **Track 9A (Hilo 1 — Listo para construir):** Ejecutar `TASK-901` $\rightarrow$ `TASK-902` $\rightarrow$ `TASK-904`/`TASK-905` $\rightarrow$ `TASK-903` (coordinando la reserva secuencial de migraciones Flyway `V33`–`V34` para 9A y `V35+` para 9B para cero colisiones).
- **Track 9B (Hilo 2 — Diseño → Construcción):**
  1. **Paso 1 (Transversal rápido):** Definir y acordar **Paletas 60-30-10 & Tokens v3.1** (`TASK-906A`) antes de abrir Google Stitch.
  2. **Paso 2 (Co-Diseño Técnico + Visual en paralelo):** Congelar Spec-First del dominio Gimnasio (`TASK-907`–`TASK-911`: ERD `V35+`, contratos `.api`, estrategias parametrizables, SSE) + diseñar las 4 pantallas clave en **Google Stitch** (`TASK-906B`).
  3. **Paso 3 (Construcción en Olas):** `TASK-906A` + `TASK-907` (cimientos visuales + POS agnóstico) $\rightarrow$ `TASK-908` + `TASK-909` + `TASK-910` (módulos `customers`, `subscriptions`, `access_control`) $\rightarrow$ `TASK-911` (integración vertical `GYM`, E2E N1–N4 y Sync-Always).

---

## ⏳ Diferidos Explícitos a Sprint 10+ / Backlog P1–P3

- **[`PB-024`](../product_backlog/01_prioridad_p1_alta.md#pb-024) (`P1`):** Panel de analítica, métricas de negocio y rentabilidad neta (`modules.analytics`) — **movido oficialmente a Sprint 10** para construirse sobre el nuevo Design System 60-30-10 y el flujo Stitch.
- **[`PB-090`](../product_backlog/02_prioridad_p2_media.md#pb-090) (`P2`):** Idempotencia transversal (`Idempotency-Key`) en caja, inventario y pagos de suscripción.
- **Acceso Nivel 2 (Hardware Externo):** Lectores de código de barras/QR USB (HID), lectores biométricos de huella (USB / SDK / agente puente local) y molinetes/torniquetes IP.
- **Acceso NFC Móvil / Tarjetas NFC:** Evaluar tarjetas físicas MIFARE/NTAG con lector USB HID vs NFC móvil.
- **Gestión Avanzada Fitness (Fase 2):** Reserva de cupos en clases grupales con horario, asignación de rutinas/entrenadores, mediciones antropométricas y portal self-service del socio.
