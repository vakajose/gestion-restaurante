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
last_updated: "2026-11-25"
---

# 🚀 Sprint 9 Planning — Hardening Fundacional (9A) + POS Agnóstico, UX/UI 60-30-10 y Gimnasio MVP v1 (9B)

> **Estado del Sprint:** `SUBDIVIDIDO EN DOS TRACKS: Sprint 9A (Listo para Ejecución) y Sprint 9B (Pasos 1 y 2 Congelados ✅ — Paso 3 Stitch UX/UI Activo)`  
> **Pack de Prompts Google Stitch (`TASK-906B`):** [`sprint_09b_ux_stitch_prompts.md`](./sprint_09b_ux_stitch_prompts.md)  
> **Sprint Previo:** [`sprint_08_backlog.md`](./sprint_08_backlog.md)  
> **Product Backlog:** [`docs/project/product_backlog/README.md`](../product_backlog/README.md)  
> **Estrategia de Ejecución:** El Sprint 9 se divide operativamente en **dos tracks paralelos/secuenciales** en hilos dedicados:
> - **Track 9A (`TASK-901`–`TASK-905`):** Bloque de ingeniería, hardening, caché Caffeine, sesión `HttpOnly` (Kiosko/POS-safe), rate limiting y `core.audit` particionable. *(Ya diseñado — listo para lanzar implementación).*
> - **Track 9B (`TASK-906`–`TASK-911`):** Evolución del Sistema de Diseño (**paletas 60-30-10** + **Google Stitch**), generalización agnóstica del POS/Catálogo y **Módulo Gimnasio MVP v1** con motores configurables por parámetros de sistema.

---

## 📋 Track 9A — Ingeniería, Hardening, Caché, Seguridad y Auditoría (`TASK-901`–`TASK-905` — *Listo para Ejecutar*)

> [!NOTE]
> Este bloque de calidad de vida, rendimiento y seguridad ya fue diseñado tomando en cuenta las necesidades del módulo `GYM` (cámara web libre en `Permissions-Policy`, sesión persistente para Kiosko y `@Version` para concurrencia de cupos/sesiones).

| Bloque | Tarea | PB Origen | Prioridad | Alcance Principal y Salvaguardas Acordadas |
| :---: | :---: | :---: | :---: | :--- |
| **Paquete 1** | **TASK-901** | [`PB-085`](../product_backlog/01_prioridad_p1_alta.md#pb-085) | `P1 - Alta` | **Hardening Concurrencia, IP Confiable, Headers HTTP y Auditoría AOP:** mapear `OptimisticLockingFailureException` (`@Version`) a `409 Conflict` en `GlobalExceptionHandler`; delegar resolución de IP en `server.forward-headers-strategy: framework`; corregir pérdida de `X-Frame-Options`/`nosniff`/`Referrer-Policy` en Nginx/Caddy **sin** restringir cámara ni lectores biométricos/USB en `Permissions-Policy` (habilitando escaneo QR `GYM`); auditar *self-invocation* AOP. |
| **Paquete 2** | **TASK-902** | [`PB-086`](../product_backlog/01_prioridad_p1_alta.md#pb-086) | `P1 - Alta` | **Caché Selectivo (`Spring Cache + Caffeine`) y Optimización `existsBy`/`getReferenceById`:** migrar los 3 `ConcurrentHashMap` sin límite a Caffeine (`maximumSize`, TTL, `recordStats()`); cachear validación de sucursal, `TenantConfig`/`BranchConfig`, `RolePermissionService` y lecturas base de catálogo con claves por `tenantId`/`branchId` e invalidación estricta `AFTER_COMMIT` (**prohibido `allEntries = true`** y prohibido cachear stock/Kardex, cupos de turno, asistencias o caja). |
| **Paquete 3A** | **TASK-903** | [`PB-087`](../product_backlog/01_prioridad_p1_alta.md#pb-087) | `P1 - Alta` | **Sesión Segura (`HttpOnly` Cookie + Access Token en RAM):** estándar completo en **Backoffice SaaS** y variante en **ERP** con salvaguardas para **(a)** recarga `F5` sin red en POS offline (Dexie) y **(b)** sesiones permanentes en **Kiosko `GYM`** (silent refresh continuo mientras haya red + excepción de `IdleTimerService` para permiso/modo Kiosko). |
| **Paquete 3B** | **TASK-904** | [`PB-088`](../product_backlog/01_prioridad_p1_alta.md#pb-088) | `P1 - Alta` | **Rate Limiting Adaptativo Parametrizable en Backoffice:** proteger `/login`, `/refresh`, `/onboarding`, `/check-slug` con clave compuesta `(IP + login/tenant)` + límite amplio por IP sobre Caffeine/Bucket4j, parametrizable desde `platform_settings` (`PlatformSettingsPage`) con fallback en `application.yml`. |
| **Paquete 3C** | **TASK-905** | [`PB-089`](../product_backlog/01_prioridad_p1_alta.md#pb-089) | `P1 - Alta` | **Módulo `core.audit` Orientado a Eventos y Tabla Particionable:** auditoría no bloqueante vía `@ApplicationModuleListener` + `@Async` (`REQUIRES_NEW` para eventos críticos) y migración Flyway con `tenant_audit_logs` particionable por rango mensual (`PARTITION BY RANGE (created_at)`) en PostgreSQL 16. |

---

## 🏋️ Track 9B — Design System 60-30-10, Stitch UX/UI, POS Agnóstico y Gimnasio MVP v1 (`TASK-906`–`TASK-911`, *En Co-Diseño*)

> [!IMPORTANT]
> **Regla de Co-Diseño SDD (ADR-0007):** Ningún ADR, esquema Flyway (`V33+`) o contrato `.api` de este track se congela sin validación explícita del usuario. Las pantallas clave del módulo `GYM` se diseñan primero con **Google Stitch** usando los tokens globales **60-30-10** del Design System v3.1.

| Bloque | Tarea | PB Origen | Prioridad | Alcance Acordado / En Co-Diseño (MVP v1) |
| :---: | :---: | :---: | :---: | :--- |
| **Paquete 4A (Temas 60-30-10)** | **TASK-906A** | [`PB-091`](../product_backlog/01_prioridad_p1_alta.md#pb-091) *(+ `PB-084`)* | `P1 - Alta` | **Rediseño `ThemeService` a 4 Temas Curados `60-30-10` y Design System v3.1 (Paso 1 ✅):** reemplazar matriz de 30 combinaciones por 4 temas dinámicos (`tecton-light`, `tecton-dark` sobre el dark azul suave actual, `forest-light` Butter Cream + Forest Green + Rojo Terracota `#B9382C` y `forest-dark` armónico) con 3 niveles perceptibles de elevación en todos los contenedores (`canvas` $\rightarrow$ `surface` $\rightarrow$ `surface-muted`), tipografía legible, `<app-drawer>` slide-over y contraste `PB-084`. |
| **Paquete 4B (Stitch UX/UI)** | **TASK-906B** | [`PB-091`](../product_backlog/01_prioridad_p1_alta.md#pb-091) | `P1 - Alta` | **Prototipado UX/UI con Google Stitch (Pantallas Estrella `GYM`):** redactar prompts alineados a tokens v3.1, iterar en Google Stitch y validar antes de programar las 4 vistas clave: **(1)** Sidebar Vivo Push-Viewport (`100vh`) + Recepción, **(2)** Kiosko de Marcación `/gym/kiosk`, **(3)** Ficha de Socio + Carnet QR Digital y **(4)** Gestor de Planes y Suscripciones. |
| **Paquete 5 (POS Core)** | **TASK-907** | [`PB-092`](../product_backlog/01_prioridad_p1_alta.md#pb-092) | `P1 - Alta` | **POS y Catálogo Agnósticos (Base Retail + Servicios, 100% Retrocompatible — `V35`):** cablear `VerticalProfileService` en `pos.component` y `catalog.component` para aislar controles gastronómicos; añadir solo `dishes.item_type` (`PHYSICAL_PRODUCT` \| `SERVICE`) y `orders.customer_id` (referencia lógica UUID sin FK cruzada, **cero columnas/metadata de suscripciones en `order_items`**) propagando `customerId` en `OrderPaidEvent`/`OrderCancelledEvent` y preservando Dexie offline + suite Restaurante. |
| **Paquete 6 (CRM)** | **TASK-908** | [`PB-093`](../product_backlog/01_prioridad_p1_alta.md#pb-093) | `P1 - Alta` | **Módulo `modules.customers` (`V36`):** tabla transversal agnóstica `customers` (CI/NIT único, nombre, foto `/uploads/customers/**`, teléfono, email, fecha nac., estado) + extensión 1:1 opcional `customer_fitness_profiles` (contacto emergencia, notas médicas, apto médico — cero nulls en Restaurante/Retail) + evento `CustomerCreatedEvent`. |
| **Paquete 7 (Suscripciones)** | **TASK-909** | [`PB-094`](../product_backlog/01_prioridad_p1_alta.md#pb-094) | `P1 - Alta` | **Módulo `modules.subscriptions` — Motor de Planes, Triggers `N:M` y Vigencias (`V37`):** `subscription_plans`, `subscription_plan_triggers` (`N:M` por `CATALOG_ITEM` de POS o `CUSTOMER_ONBOARDING` para pruebas gratuitas sin venta, refs lógicas sin FK cruzada), `customer_subscriptions` (`@Version`, multi-plan, `source_order_id` nullable/lógico, Patrón State, inicio diferido editable en suscripción), `subscription_freezes` (sobre `customer_subscriptions`, solo prorroga `end_date`), reutilización del creador de ítems del catálogo en UI y anulación auditable `CANCELLED` (automática si `used_count == 0`, parametrizable con autorizaciones si `used_count > 0`). |
| **Paquete 8 (Asistencia en `subscriptions`)** | **TASK-910** | [`PB-095`](../product_backlog/01_prioridad_p1_alta.md#pb-095) | `P1 - Alta` | **Control de Acceso Cohesionado en `modules.subscriptions` (`V37`):** `access_credentials` (`1:N`: QR Digital hoy, listo para múltiples huellas/RFID) + `attendance_logs` en transacción ACID local. Motor **Chain + Specification + Strategy** (multi-plan `PRESERVE_LIMITED_FIRST`\|`CONSUME_LIMITED_FIRST`, anti-rebote condicional `LIMITED_ONLY`\|`ALL_PLANS`\|`DISABLED`, modo offline `READ_ONLY_CACHE`\|`OPTIMISTIC_ALLOW` $\rightarrow$ `OFFLINE_OPTIMISTIC`). SSE (`fetch` streaming) hacia **Sidebar Vivo Push-Viewport (`100vh`)** (`access:live_feed`), Vista Recepción (`access:checkin`) y **Kiosko `/gym/kiosk`** (`access:checkin_kiosk`). |
| **Paquete 9 (Vertical GYM)** | **TASK-911** | [`PB-096`](../product_backlog/01_prioridad_p1_alta.md#pb-096) | `P1 - Alta` | **Activación Plantilla `GYM`, Menú Dinámico, Onboarding Fitness y Quick Wins MVP v1:** activar `BusinessVertical.GYM` (`enabled=true`), nuevas capabilities en `VerticalCapabilitiesDto` y `NavigationRegistryService`, presets de Onboarding Gimnasio, permisos granulares (`subscription_plans:*`, `subscriptions:*`, `customers:*`, `access:*`) y *Quick Wins*: alertas por vencer (3–5 días) con renovación 1-clic / `wa.me`, Pase Diario exprés y contador de ingresos del día. |

---

## 🧭 Estrategia de Ejecución Paralela (Track 9A + Track 9B)

- **Track 9A (Hilo 1 — Listo para construir):** Ejecutar `TASK-901` $\rightarrow$ `TASK-902` $\rightarrow$ `TASK-904`/`TASK-905` $\rightarrow$ `TASK-903` (coordinando la reserva secuencial de migraciones Flyway `V33`–`V34` para 9A y `V35+` para 9B para cero colisiones).
- **Track 9B (Hilo 2 — Diseño → Construcción):**
  1. **Paso 1 (Transversal rápido):** Definir y acordar **Paletas 60-30-10 & Tokens v3.1** (`TASK-906A`) antes de abrir Google Stitch.
  2. **Paso 2 (Co-Diseño Técnico + Visual en paralelo):** Congelar Spec-First del dominio Gimnasio (`TASK-907`–`TASK-911`: ERD `V35+`, contratos `.api`, estrategias parametrizables, SSE) + diseñar las 4 pantallas clave en **Google Stitch** (`TASK-906B`).
  3. **Paso 3 (Construcción en Olas):** `TASK-906A` + `TASK-907` (cimientos visuales + POS agnóstico) $\rightarrow$ `TASK-908` + `TASK-909` + `TASK-910` (módulos `customers` y `subscriptions` con submódulo cohesionado de acceso/SSE) $\rightarrow$ `TASK-911` (integración vertical `GYM`, E2E N1–N4 y Sync-Always).

---

## ⏳ Diferidos Explícitos a Sprint 10+ / Backlog P1–P3

- **[`PB-024`](../product_backlog/01_prioridad_p1_alta.md#pb-024) (`P1`):** Panel de analítica, métricas de negocio y rentabilidad neta (`modules.analytics`) — **movido oficialmente a Sprint 10** para construirse sobre el nuevo Design System 60-30-10 y el flujo Stitch.
- **[`PB-090`](../product_backlog/02_prioridad_p2_media.md#pb-090) (`P2`):** Idempotencia transversal (`Idempotency-Key`) en caja, inventario y pagos de suscripción.
- **[`PB-097`](../product_backlog/02_prioridad_p2_media.md#pb-097) (`P2`):** Módulo de Control y Seguimiento Fitness de Socios (salud, peso, medidas antropométricas y avances sobre `customer_fitness_profiles`).
- **[`PB-098`](../product_backlog/02_prioridad_p2_media.md#pb-098) (`P2`):** Evolución a PWA Completa (Service Worker, App-Shell y sincronización offline de alto volumen sobre Dexie.js).
- **Acceso Nivel 2 (Hardware Externo):** Lectores de código de barras/QR USB (HID), lectores biométricos de huella (USB / SDK / agente puente local) y molinetes/torniquetes IP.
- **Acceso NFC Móvil / Tarjetas NFC:** Evaluar tarjetas físicas MIFARE/NTAG con lector USB HID vs NFC móvil.
- **Gestión Avanzada Fitness (Fase 2):** Reserva de cupos en clases grupales con horario, asignación de rutinas/entrenadores, mediciones antropométricas y portal self-service del socio.
