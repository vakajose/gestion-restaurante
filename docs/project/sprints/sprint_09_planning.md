---
title: "Sprint 9 Planning (Borrador Vivo): Hardening, Caché Selectivo Caffeine, Seguridad de Sesión, Rate Limiting, Auditoría y Nuevas Funcionalidades"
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
last_updated: "2026-11-25"
---

# 🚀 Sprint 9 Planning — Hardening, Caché Selectivo, Seguridad, Auditoría y Continuidad Funcional

> **Estado del Sprint:** `PLANIFICACIÓN VIVA / EN DISEÑO (Abierto para incorporar nuevas funcionalidades)`  
> **Sprint Previo:** [`sprint_08_backlog.md`](./sprint_08_backlog.md)  
> **Product Backlog:** [`docs/project/product_backlog/README.md`](../product_backlog/README.md)  
> **Objetivo Base (Bloque Fundacional):** Incorporar patrones de alto retorno en resiliencia, rendimiento, seguridad y observabilidad sin romper la arquitectura **Spring Modulith** ni la UX operativa (POS offline y futuro módulo `GYM`), mientras se suman los requerimientos funcionales del ciclo.

---

## 📋 Tareas Fundacionales Planificadas — Sprint 9 (`TASK-901`–`TASK-905`)

> [!NOTE]
> Este mapa recoge el bloque de **calidad de vida, seguridad y rendimiento** acordado en Fase 1 (Co-Diseño) y permanece abierto para incorporar nuevas tareas funcionales (`PB-024`, `PB-084` y próximos requerimientos de negocio) antes de iniciar la ejecución en rama `feat/sprint-9`.

| Bloque | Tarea | PB Origen | Prioridad | Alcance Principal y Salvaguardas Acordadas |
| :---: | :---: | :---: | :---: | :--- |
| **Paquete 1** | **TASK-901** | [`PB-085`](../product_backlog/01_prioridad_p1_alta.md#pb-085) | `P1 - Alta` | **Hardening Concurrencia, IP Confiable, Headers HTTP y Auditoría AOP:** mapear `OptimisticLockingFailureException` (`@Version`) a `409 Conflict` en `GlobalExceptionHandler`; delegar resolución de IP en `server.forward-headers-strategy: framework`; corregir pérdida de `X-Frame-Options`/`nosniff`/`Referrer-Policy` en Nginx/Caddy **sin** restringir cámara ni lectores biométricos/USB en `Permissions-Policy` (por futuro `GYM`); auditar *self-invocation* AOP y detectar complejidad real candidata a dominio puro sin dogma hexagonal. |
| **Paquete 2** | **TASK-902** | [`PB-086`](../product_backlog/01_prioridad_p1_alta.md#pb-086) | `P1 - Alta` | **Caché Selectivo (`Spring Cache + Caffeine`) y Optimización `existsBy`/`getReferenceById`:** migrar los 3 `ConcurrentHashMap` sin límite a Caffeine (`maximumSize`, TTL, `recordStats()`); cachear validación de sucursal en `JwtAuthenticationFilter`, `TenantConfig`/`BranchConfig` (corrigiendo *self-invocation* `this.getString`), `RolePermissionService` y lecturas base de catálogo con claves por `tenantId`/`branchId` e invalidación estricta IN/OUT `AFTER_COMMIT` (**prohibido `allEntries = true`** y prohibido cachear stock/Kardex, cupos de turno o caja). Barrido seguro de `existsByIdAndTenantId` y `getReferenceById` tras verificar tenant. |
| **Paquete 3A** | **TASK-903** | [`PB-087`](../product_backlog/01_prioridad_p1_alta.md#pb-087) | `P1 - Alta` | **Sesión Segura (`HttpOnly` Cookie + Access Token en RAM):** aplicar estándar completo en **Backoffice SaaS** (`backoffice-frontend`) y diseñar en **ERP** (`frontend`) la variante con salvaguardas para **(a)** recarga `F5` sin red en POS offline (Dexie) y **(b)** no entorpecer sesiones permanentes tipo Kiosko `GYM` (silent refresh continuo mientras haya red + diseño de excepción `IdleTimerService` / token de alcance mínimo en Kiosko cuando entre `GYM`). |
| **Paquete 3B** | **TASK-904** | [`PB-088`](../product_backlog/01_prioridad_p1_alta.md#pb-088) | `P1 - Alta` | **Rate Limiting Adaptativo Parametrizable en Backoffice:** proteger `/login`, `/refresh`, `/onboarding`, `/check-slug` con clave compuesta `(IP + login/tenant)` (sin bloquear NAT de sucursales) + límite amplio por IP sobre Caffeine/Bucket4j, con parámetros gestionables desde `platform_settings` (`PlatformSettingsPage`) y fallback en arranque (`application.yml`). |
| **Paquete 3C** | **TASK-905** | [`PB-089`](../product_backlog/01_prioridad_p1_alta.md#pb-089) | `P1 - Alta` | **Módulo `core.audit` Orientado a Eventos y Tabla Particionable:** auditoría no bloqueante vía `@ApplicationModuleListener` + `@Async` (`REQUIRES_NEW` para eventos críticos que lanzan excepción como `SUSPICIOUS_TOKEN_REUSE_DETECTED`) y migración Flyway con `tenant_audit_logs` preparada para particionamiento mensual (`PARTITION BY RANGE (created_at)`) en PostgreSQL 16 y mantenimiento/retención. |

---

## 📌 Candidatos Funcionales y UI/UX en Evaluación para Sprint 9

- **[`PB-024`](../product_backlog/01_prioridad_p1_alta.md#pb-024) (`P1`):** Panel de analítica, métricas de negocio y rentabilidad neta (`modules.analytics`), pospuesto explícitamente desde Sprint 8.
- **[`PB-084`](../product_backlog/02_prioridad_p2_media.md#pb-084) (`P2`):** Jerarquía tonal y contraste visual en Modo Oscuro/Claro (Creador de Combos y superficies).
- **Nuevas funcionalidades por definir:** Se irán anexando aquí conforme avance la definición funcional del Sprint 9.

---

## ⏳ Diferidos Explícitos a Sprint 10 / Backlog P2

- **[`PB-090`](../product_backlog/02_prioridad_p2_media.md#pb-090) (`P2`):** Idempotencia transversal (`Idempotency-Key`) más allá de `OrderServiceImpl` (caja, inventario, pagos de suscripción).
