---
title: "Informe de Capacidad Base, Estrés y Seguridad Bajo Carga v1.0.0"
category: "testing"
tags:
  - performance
  - capacity
  - k6
  - actuator
  - security
  - pb-101
  - adr-0026
last_updated: "2026-12-16"
status: "verified"
---

# 📊 Informe de Capacidad Base, Estrés y Seguridad Bajo Carga (`v1.0.0`)

> ⬅️ **Navegación:** [Inventario de Pruebas](./inventario_de_pruebas.md) | [Tablero Sprint 10](../tasks.md) | [ADR-0026 Infraestructura Cloud](../adr/0026_cloud_infrastructure_and_deployment_stack.md) | [ADR-0034 Caché Caffeine](../adr/0034_selective_caffeine_cache_and_invalidation.md) | [Suite `scripts/perf/`](../../scripts/perf/README.md)

---

## 1. Resumen Ejecutivo

La auditoría de rendimiento, concurrencia y seguridad bajo carga (**`TASK-1048` / `PB-101` / `ADR-0026`**) ejecutó de extremo a extremo la suite reproducible **Grafana `k6` v0.55.0** + telemetría interna `/actuator/metrics` contra el stack completo `docker/docker-compose.testing-local.yml` (PostgreSQL 16 + Spring Boot 4.1.x con Java 25 Virtual Threads + Angular 22 + React 19 + Caddy).

- **Gate `v1.0.0` (`60 → 100 VUs` con think-time humano realista):** **APROBADO** con **`0.00%` errores `5xx`** (`0 / 3,105`), **`0.00%` respuestas inesperadas**, **`p95 = 23.21 ms`** (umbral `< 300 ms`) y `hikaricp.connections.pending = 0`.
- **Rampa de Estrés (`50 → 300 VUs`):** Sostuvo **`56,662` peticiones HTTP (`452.12 req/s`)** con **`0.00%` `5xx` (`0 / 56,661`)** y **`p95 = 182.49 ms`** sin saturar CPU ni agotar memoria JVM (`319.8 MB` post-carga).
- **Dos bugs críticos de concurrencia descubiertos y corregidos en el código backend (TDD `Red → Green → Refactor`)** antes de la certificación final:
  1. **Self-deadlock HikariCP en `AccessLiveStreamService.onCheckInRecorded`** durante check-ins concurrentes de gimnasio (degradaba `E4` a `p95 = 10.01 s` y `1.66%` `500` $\rightarrow$ corregido a **`0.00%` `5xx`** y **`p95 = 70.31 ms`**).
  2. **Contención optimista `@Version` innecesaria en ítems POS ilimitados** (`ShiftMenuItemRepository.decrementQuota`, que generaba `58 / 269` `409 Conflict` bajo 20 VUs $\rightarrow$ corregido con `incrementUnlimitedSoldCount` hasta lograr **`271 / 271` `201 Created` (`0%` `409`)**).

---

## 2. Entorno Medido vs. Entorno Productivo OCI (Nota Metodológica)

| Dimensión | Entorno Medido (`testing-local` Docker) | Entorno Productivo Objetivo (`OCI` según `ADR-0026`) |
| :--- | :--- | :--- |
| **CPU Host** | `16` vCPU (`AMD Ryzen 7 7840HS with Radeon 780M Graphics`) | `VM 1` App: `1 OCPU` ARM64 Ampere / `VM 2` DB: `1 OCPU` |
| **Memoria RAM Host / VM** | `13 GiB` RAM + `4.0 GiB` Swap | `VM 1` App: `8 GB` RAM / `VM 2` DB: `4 GB` RAM |
| **Pool HikariCP (`maximum-pool-size`)** | **`10`** (`application-testing-local.yml`, `minimum-idle: 2`) | **`15`** (`application-prod.yml`, `minimum-idle: 5`) |
| **JVM & Concurrencia** | Java 25 LTS + `spring.threads.virtual.enabled: true` | Java 25 LTS + Virtual Threads |
| **Consumo Observado Contenedores** | `backend`: `632.9 MiB` / `postgres`: `505.6 MiB` / `caddy`: `13.84 MiB` | Presupuesto holgado dentro de `8 GB` (`VM 1`) y `4 GB` (`VM 2`) |
| **Edge Proxy** | Caddy HTTP (`localhost` / `app.localhost` / `api.localhost`) | Caddy TLS automático Let's Encrypt (`tecton.work`) |
| **Volumen Persistido en la Corrida** | **`15,923` órdenes POS** + **`9,152` check-ins** en PostgreSQL 16 | N/A |

> [!IMPORTANT]
> La ejecución local mide el throughput de la pila completa (red interna Docker, Caddy, JVM, JPA/Hibernate, Spring Modulith Outbox y PostgreSQL 16) en hardware de `16` núcleos locales con un pool **más restrictivo (`hikari.max = 10`)** que producción (`15`). La sección de dimensionamiento para **OCI `1 OCPU / 8 GB`** aplica una **extrapolación analítica conservadora** penalizando el techo de CPU respecto a los `16` vCPUs locales.

---

## 3. Resultados por Escenario (`scripts/perf/`)

Todos los datos corresponden a la corrida certificada post-fixes (`./scripts/perf/run-k6.sh all`, código de salida `0`).

### 3.1 Resumen Cuantitativo de Escenarios Individuales (`E1`–`E4`), Gate y Estrés

| Escenario / Archivo `k6` | Carga (`VUs` / Duración) | Requests Totales | Throughput | Checks OK | `5xx` (`server_errors`) | Latencia `avg` | Latencia `med` | Latencia `p95` | Latencia `max` |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **`E1` Auth & Rate Limit** (`e1_auth_ratelimit.js`) | `2` VUs (`15s`) + burst `15` iters (`1` VU) | `30` | `1.68 req/s` | `25/30` (`83.33%`*) | **`0.00%`** (`0/30`) | `24.13 ms` | `14.31 ms` | **`63.03 ms`** | `80.58 ms` |
| **`E2` Warm Menú/RBAC + `ETag` `304`** (`e2_menu_rbac_cache.js`) | `30` VUs (`20s`) | `4,681` | **`232.74 req/s`** | **`4,680/4,680` (`100%`)** | **`0.00%`** (`0/4,680`) | `3.38 ms` | `2.59 ms` | **`8.76 ms`** | `43.69 ms` |
| **`E3` POS Catálogo + Checkout** (`e3_pos_checkout.js`) | `20` VUs (`20s`, `10` platos) | `542` | `24.86 req/s` | **`542/542` (`100%`)** | **`0.00%`** (`0/542`) | `25.02 ms` | `21.45 ms` | **`56.51 ms`** | `358.83 ms` |
| **`E4` Gym Check-in + Logs** (`e4_gym_checkin_sse.js`) | `15` VUs (`20s`, `40` socios) | `458` | `21.26 req/s` | **`687/687` (`100%`)** | **`0.00%`** (`0/458`) | `12.95 ms` | `8.68 ms` | **`70.31 ms`** | `89.08 ms` |
| **Gate `v1.0.0`** (`suite_gate_and_stress.js`, `MODE=gate`) | Rampa `10→60→80→100` VUs (`70s`, think `1–3s`) | `3,106` | `43.38 req/s` | **`2,313/2,313` (`100%`)** | **`0.00%`** (`0/3,105`) | **`8.05 ms`** | `2.78 ms` | **`23.21 ms`** | `43.58 ms` |
| **Stress Ramp** (`suite_gate_and_stress.js`, `MODE=stress`) | Rampa `50→100→150→200→250→300` VUs (`125s`, think `0.2–0.6s`) | `56,662` | **`452.12 req/s`** | `41,929/42,012` (`99.80%`**) | **`0.00%`** (`0/56,661`) | `46.27 ms` | `19.67 ms` | **`182.49 ms`** | `602.92 ms` |

> *Notas sobre respuestas `4xx` esperadas en pruebas extremas:*  
> `*` En **`E1`**, los `5` logins rechazados sobre `10` ocurrieron porque ambos VUs autenticaron **exactamente con el mismo usuario** (`perfadmin`) en paralelo, disparando bloqueo optimista `@Version` esperado en `AppUser.last_login_at` (`409 Conflict`, sin `5xx`); los `5` `429 Too Many Requests` del burst de fuerza bruta y el `refresh` pasaron `100%`.  
> `**` En **`Stress 300 VUs`**, los `83` fallos sobre `8,421` check-ins `E4` (`0.98%` de `E4`, `0.14%` del total) corresponden al mismo mecanismo `@Version` cuando `300` VUs ciclan sobre `40` socios sembrados (`~7.5` solicitudes simultáneas por socio sobre `CustomerSubscription.used_count`), retornando `409 Conflict` controlado (`0` `5xx`).

### 3.2 Impacto Medido de `PB-102` (Caché Menús/RBAC + `ETag`)

- **`GET /api/v1/company/vertical-profile`, `/api/v1/company`, `/api/v1/company/branches`** bajo **`30 VUs`** constantes (`E2`):
  - **Baseline pre-`PB-102` (`TASK-1047`):** cada arranque/consulta de perfil vertical ejecutaba `ensureSeeded()` + ~`40` consultas SQL por petición (`MenuAndRbacCacheIntegrationTest`).
  - **Estado actual (`PB-102` + Caffeine + `ETag`):** **`0` consultas SQL en warm cache** (verificado en test de integración Hibernate Statistics), **`232.74 req/s`** sostenidos, **`1,170` respuestas `304 Not Modified`** (`58.17/s`, `100%` aciertos condicionales) y **`p95 = 8.76 ms`** (`avg = 3.38 ms`).

### 3.3 Telemetría Actuator Pre-Carga vs. Post-Carga

| Métrica Actuator (`/actuator/metrics/*`) | Pre-Carga (`ACTUATOR_SNAPSHOT_PRE`) | Post-Carga (`ACTUATOR_SNAPSHOT_POST`) | Variación / Diagnóstico |
| :--- | :---: | :---: | :--- |
| `hikaricp.connections.active` | `0` | `0` | Sin fugas de conexiones tras `56,662` peticiones |
| `hikaricp.connections.pending` | `0` | `0` | Sin colas pendientes post-estrés |
| `hikaricp.connections.idle` / `max` | `2` / `10` | `10` / `10` | Pool completamente drenado y estable |
| `jvm.memory.used` | `428,652,672` B (`~408.8 MiB`) | `319,835,528` B (`~305.0 MiB`) | GC saludable; sin crecimiento lineal ni memory leak |
| `jvm.threads.live` | `27` | `36` | Threads estables tras Virtual Threads + tareas async |
| `process.cpu.usage` / `system.cpu.usage` | `0.00%` / `6.25%` | `10.26%` / `20.95%` | Margen amplio de CPU post-estrés |

En PostgreSQL (`restaurant_testing`) al cierre de la suite, Spring Modulith Outbox (`event_publication`) registró **`15,923` `OrderPaidEvent`** despachados hacia `InventoryEventListener`, `SubscriptionEventListener` y `BackofficeTelemetryListener`, con **`0` filas** para `AccessLiveStreamService.onCheckInRecorded`.

---

## 4. Auditoría de Seguridad Bajo Carga

1. **Protección Edge en Caddy (`Caddyfile.cloud` y `Caddyfile.testing-local`):**
   - Peticiones a `http://api.localhost/actuator/metrics` y `http://localhost/actuator/metrics` retornaron **`404 Not Found`** tanto antes como después de la rampa de estrés (bloqueo de `/actuator/*` manteniendo solo `/actuator/health` $\rightarrow$ `200`).
2. **RBAC JWT estricto en Actuator (`ActuatorMetricsSecurityIntegrationTest` + `snapshot_actuator.js`):**
   - Petición interna `http://backend:8080/actuator/metrics` sin token $\rightarrow$ **`401 Unauthorized`**.
   - Token de usuario tenant (`ADMIN_TENANT`) $\rightarrow$ **`401 Unauthorized`** (audiencia rechazada por `BackofficeSecurityConfig`).
   - Token `SUPERADMIN` plataforma $\rightarrow$ **`200 OK`**.
3. **Resiliencia `AuthRateLimitFilter` bajo ráfaga (`E1`):**
   - Burst de `15` intentos inválidos consecutivos sobre `POST /api/v1/auth/login` disparó **`5` bloqueos `429 Too Many Requests`** y `0` errores `5xx`.

---

## 5. Hallazgos de Concurrencia Descubiertos y Corregidos

### Hallazgo 1 (Crítico — Resuelto): Self-Deadlock HikariCP en `AccessLiveStreamService.onCheckInRecorded`
- **Síntoma inicial (`E4`, `15 VUs`, pool `max=10`):** latencia **`p95 = 10.01 s`** y **`1.66%` (`4/240`) errores HTTP `500`** (`SQLTransientConnectionException: Connection is not available, request timed out after 10000ms (total=10, active=10, idle=0)`).
- **Causa raíz:** `AccessLiveStreamService.onCheckInRecorded` usaba `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)` sin `@Async`. Al estar `spring-modulith-starter-jpa` activo, `CompletionRegisteringAdvisor` intercepta **todos** los `@TransactionalEventListener`, inserta en `event_publication` (se observaron `114` filas espurias con `9` incompletas) y ejecuta `DefaultEventPublicationRegistry.markProcessing` (`REQUIRES_NEW`) dentro de `afterCompletion` **antes de que Spring devuelva la conexión JDBC externa a HikariCP**. Con concurrencia `>= pool max` (`15 >= 10`), los `10` hilos retienen la Conexión #1 esperando una Conexión #2 inexistente.
- **Solución aplicada (`AccessLiveStreamService.java` + `AccessLiveStreamServiceTest.java`):** reemplazado por `@EventListener` + `TransactionSynchronizationManager.registerSynchronization(afterCommit -> broadcast(event))` (con fallback inmediato si no hay transacción activa). Eliminado el registro en `event_publication` para emisiones SSE efímeras en memoria y **corregido `E4` a `0.00%` `5xx` y `p95 = 70.31 ms`**.
- **Recomendación preventiva (`P2`, Backlog Post-Release):** otros `4` listeners síncronos de invalidación de caché Caffeine en memoria (`CatalogCacheSupport`, `BranchOwnershipCacheService`, `RolePermissionService`, `TenantEntitlementServiceImpl`) también usan `@TransactionalEventListener(AFTER_COMMIT)` sin `@Async`. No afectaron la carga operativa normal porque solo corren en escrituras administrativas poco frecuentes, pero exhiben el mismo patrón teórico si concurren `>= hikari.max` mutaciones administrativas simultáneas; conviene migrarlos a `@EventListener + TransactionSynchronization` o `@Async` en la siguiente iteración.

### Hallazgo 2 (Alto — Resuelto): Contención `@Version` en Ítems POS Ilimitados (`DailyMenuServiceImpl`)
- **Síntoma inicial (`E3`, `20 VUs` sobre un mismo plato):** `58` de `269` órdenes (`21.6%`) fallaron con **`409 Conflict` (`RESOURCE_CONFLICT`)** aunque el ítem fuera `Catálogo Completo` (`isUnlimited = true`).
- **Causa raíz:** `ShiftMenuItemRepository.decrementQuota(...)` ejecutaba `WHERE s.id = :id AND ... AND s.version = :version` también para ítems con `isUnlimited = true` para actualizar `soldCount`.
- **Solución aplicada (`ShiftMenuItemRepository.incrementUnlimitedSoldCount` + `DailyMenuServiceImpl.enforceAndDecrementQuota` + `DailyMenuServiceUnlimitedQuotaTest`):** incremento atómico directo sin predicado `version` cuando `isUnlimited = true`, preservando estrictamente el bloqueo optimista `decrementQuota` cuando existen cupos finitos. Resultado en `E3`: **`271/271` órdenes `201 Created` (`0` `409`, `0` `5xx`)**.

### Hallazgo 3 (Informativo — Comportamiento Esperado bajo Contención Extrema)
- **`AppUser.last_login_at` (`E1`) y `CustomerSubscription.used_count` (`E4` a `300 VUs`):** cuando múltiples clientes concurrentes operan en el mismo milisegundo exactamente sobre el mismo usuario de login o el mismo socio de gimnasio, Hibernate `@Version` rechaza el segundo hilo con `409 Conflict` manejado limpiamente por `GlobalExceptionHandler` (`0%` `5xx`). Para escenarios reales (`1` usuario por caja / `1` socio por escaneo), el impacto es nulo.

---

## 6. Dimensionamiento Conservador para OCI `1 OCPU / 8 GB RAM` (`VM 1`)

Con base en la carga de `Gate v1.0.0` (`100 VUs` con think-time `1–3 s` $\rightarrow$ **`43.38 req/s`**, `p95 = 23.21 ms`), el techo sin errores `5xx` medido localmente (`300 VUs`, **`452.12 req/s`**, `p95 = 182.49 ms`), el footprint de memoria del contenedor backend (`~305 MiB` JVM usada / `~633 MiB` RSS total tras estrés) y la configuración de producción (`hikari.maximum-pool-size: 15`, `VM 1 = 1 OCPU / 8 GB`, `VM 2 Postgres = 1 OCPU / 4 GB`):

1. **Capacidad Segura Recomendada (`v1.0.0`, con margen amplio de CPU en `1 OCPU` ARM64):**
   - **Zona Verde (`p95 < 150 ms`, CPU `< 60%` estimado):** **`50–80 VUs` activos simultáneos** (aproximadamente **`8–15` negocios activos en hora pico** con `3–6` terminales POS / recepción / administración operando concurrentemente, `~25–40 req/s` sostenidos gracias a Caché Caffeine `PB-102` + `ETag 304`).
   - **Techo Operativo de Gate en `1 OCPU`:** **`~100–120 VUs` realistas con think-time humano (`1–3 s`)**, donde Hikari `max = 15` mantiene suficiente holgura mientras la latencia por consulta en Postgres sea `< 15–25 ms`.
2. **Cuándo escalar (`Scale-Up` de `VM 1` o `VM 2` a `2 OCPU`):**
   - Al superar **`~15–20` negocios simultáneos en hora pico** (`> 100` cajeros/recepciones operando sin pausa al mismo tiempo), o si la saturación sostenida de `1 OCPU` durante picos de apertura/cierre de caja y check-in supera el `75%` de CPU (`process.cpu.usage` / métricas OCI).
3. **Verificación de Costos:** Esta capacidad se sostiene con **costo infraestructura adicional \$0** sobre el Free Tier / instancia base OCI ya prevista en `ADR-0026`.
