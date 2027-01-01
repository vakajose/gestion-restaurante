---
title: "02. Especificación Técnica de Backend"
category: "sdd"
tags:
  - sdd
  - backend
  - java25
  - spring-boot
  - spring-modulith
last_updated: "2026-11-25"
status: "verified"
---

# 02. Especificación Técnica de Backend

> [!NOTE]
> Para los diagramas C4 y secuencias del backend consulta [c4_level3_backend_modulith.md](../project/architecture/01-c4-system/c4_level3_backend_modulith.md) y [04-behavior-and-flows/](../project/architecture/04-behavior-and-flows/sequence_pos_order_deduction.md). Para el plano Backoffice SaaS consulta [02_backoffice_backend_api_spec.md](../backoffice/sdd/02_backoffice_backend_api_spec.md).

## 1. Stack Base, Perfiles Twelve-Factor y Errores

- **Runtime:** Java 25 LTS (Amazon Corretto), Spring Boot `4.1.1`, Spring Modulith `2.1.1`, Virtual Threads (`spring.threads.virtual.enabled=true`), Jackson UTC (`write-dates-as-timestamps: false`), Flyway (`V1`–`V34`), PostgreSQL 16.
- **Perfiles reales (`backend/src/main/resources/application*.yml`):**
  - `dev` (default): PostgreSQL `restaurant_dev` (o `SPRING_DATASOURCE_URL`), ejecuta `DataInitializer` y seeders demo (`@Profile({"dev", "test"})`).
  - `testing-local`: Contenerizado sin seeds demo (`restaurant_testing`).
  - `staging` y `prod`: Variables de entorno obligatorias (`SPRING_DATASOURCE_URL`, `JWT_SECRET`, `PLATFORM_JWT_SECRET`, `CORS_ALLOWED_ORIGINS`), `flyway.clean-disabled=true`, cookies de refresh `Secure` (`app.security.cookies.secure: true`) y supresión de stacktraces.
  - `test` (`src/test/resources/application-test.yml`): H2 en modo PostgreSQL (`ddl-auto: create-drop`, `flyway.enabled: false`, `app.security.rate-limit.enabled: false` salvo pruebas de rate limit).
  - *(Toda autenticación opera nativamente mediante JWT HMAC-SHA256 y Argon2id sin proveedores OIDC externos; la audiencia `platform-backoffice` aísla el Backoffice).*
- **Errores RFC 7807 y Concurrencia:** `GlobalExceptionHandler` (`@RestControllerAdvice`) mapea `DomainException` (`EntityNotFoundException`, `BusinessRuleException`, `ResourceConflictException`, `ValidationException`, `UnauthorizedOperationException`, `InsufficientStockException`, `ItemSoldOutException`, `ShiftRequiredException`, `PayloadTooLargeException`, `EntitlementBlockedException`) y excepciones JPA `@Version` (`ObjectOptimisticLockingFailureException`, `OptimisticLockingFailureException`, `OptimisticLockException` -> `409 Conflict` / `CONCURRENT_MODIFICATION`) a `ProblemDetail` con `errorCode`, `timestamp` y `tenantId`.
- **IP Confiable y Caché:** `ClientIpResolver` delega la IP real en `request.getRemoteAddr()` junto a `server.forward-headers-strategy: framework` (`internal-proxies`). `CacheConfig` administra `11` cachés acotadas **Caffeine** con `recordStats()` e invalidación `AFTER_COMMIT` (`CacheEvictionSupport`, [ADR-0034](../adr/0034_selective_caffeine_cache_and_invalidation.md)).

---

## 2. Estructura Modular (`com.restaurant.app`) y Contratos `.api` Verificados

La verificación `ApplicationModules.of(RestaurantApplication.class).verify()` (`RestaurantModularityTests`) prohíbe dependencias circulares e inyección directa de repositorios ajenos.

### 2.1 Núcleo `core.*`
| Paquete | Contratos Públicos / Servicios Clave | Responsabilidad |
| :--- | :--- | :--- |
| **`core.common`** | `BaseTenantEntity`, `BaseBranchEntity`, `GlobalExceptionHandler`, `core.common.exception.*` | Infraestructura transversal, excepciones tipadas en Java puro (`ErrorKind`; solo `GlobalExceptionHandler` las traduce a HTTP) y servicio estático de `/uploads/**` (`WebConfig`) |
| **`core.security.api`** | `UserPublicApi`, `RolePublicApi`, `SessionPublicApi`, `PasswordChangePolicyPort` | CRUD usuarios/perfiles/PIN (`ProfileController`, `UserController`), roles dinámicos y matriz de permisos (`RoleController`), rotación de refresh tokens + cookies `HttpOnly` (`RefreshTokenCookieHelper`, [ADR-0035](../adr/0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md)), `AuthRateLimitFilter` + `CaffeineRateLimiterAdapter` ([ADR-0036](../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md)), `countUsersByTenant` y `findFirstTenantLoginAt` |
| **`core.audit.api`** | `TenantAuditPublicApi`, `TenantAuditEvent`, `ImmediateSecurityAuditEvent`, `TenantAuditLogDto` | Auditoría multi-tenant asíncrona (`@ApplicationModuleListener` + `@EventListener @Async` en `REQUIRES_NEW` vía `TenantAuditWriter`), tabla particionada `tenant_audit_logs` (`V34`) y mantenimiento mensual programado (`TenantAuditPartitionMaintenanceService`, [ADR-0036](../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md)) |
| **`core.config.api`** | `PlatformSettingsService`, `TenantConfigService`, `BranchConfigService` | Configuración global de plataforma (`platform_settings`) y overrides heredados; `FlywayConfig` |
| **`core.entitlements.api`** | `TenantEntitlementService`, `TenantEntitlementPort`, `TenantEntitlementChangedEvent` | Caché O(1) de suscripciones/cuotas (`assertLoginAllowed`, `assertPosAndShiftOperationsAllowed`, `assertQuotaAvailable`, `getEntitlementView`, `evict`). Implementado por `TenantEntitlementPortImpl` en `modules.backoffice.internal` |
| **`core.storage.api`** | `MediaStorageService` (`storeDishImage`, `deleteByUrl`, `getActiveProvider`, `getMaxFileSizeBytes`, `testActiveConnection`) | Almacenamiento agnóstico con `LocalStorageStrategy` (`./uploads/dishes/`, `/uploads/dishes/`) y `S3CompatibleStorageStrategy` (OCI/S3/R2/MinIO), validación MIME/magic-bytes y límite por defecto `1 MB` ([ADR-0028](../adr/0028_agnostic_media_storage_and_platform_settings.md)) |

### 2.2 Módulos de Negocio `modules.*`
| Módulo | API Pública `.api` / Eventos | Controladores REST |
| :--- | :--- | :--- |
| **`modules.company`** | `CompanyPublicApi`, `BranchPublicApi`, `OnboardingPublicApi`, `VerticalProfileDto`, `OnboardingGuideProgressDto`, `TenantOnboardedEvent` | `CompanyController` (`/api/v1/company`, `/entitlements`, `/vertical-profile`, `/onboarding-guide`), `PublicVerticalController` (`/api/v1/public/verticals`), `BranchController` (`/api/v1/branches`), `OnboardingController` (`/api/v1/auth/onboarding`, `/check-slug`, `/onboarding/check-availability`, `POST /api/v1/backoffice/tenants`) |
| **`modules.configuration`** | `ConfigurationPublicApi`, `SystemParameter` (24 parámetros), `ParameterUpdatedEvent` | `ConfigurationController` (`/api/v1/parameters` con `ETag` SHA-256, `PATCH /{key}`, `DELETE /{key}`) |
| **`modules.catalog`** | `CatalogPublicApi`, `DailyMenuPublicApi`, `CatalogConsumptionResolver` (`ConsumptionResolverPort`) | `CatalogController` (`/api/v1/catalog/{categories,ingredients,dishes,combos,modifier-groups}`), `DailyMenuController` (`/api/v1/catalog/{menus,service-sessions,shifts}`) |
| **`modules.inventory`** | `InventoryPublicApi`, `core.inventory.api.ConsumptionResolverPort` | `InventoryController` (`/api/v1/inventory/{items,stock,kardex,batch-loads,stock/adjust,stock/initial}`) |
| **`modules.pos`** | `PosPublicApi`, `OrderPaidEvent`, `OrderCancelledEvent` (`CancellationPolicy`, `CancellationStockDisposition`) | `OrderController` (`/api/v1/pos/orders`, `/sync`, `/{orderId}/cancel`), `PromotionController` (`/api/v1/pos/{promotions,pricing-rules}`) |
| **`modules.finance`** | `FinancePublicApi` (`openShift`, `findActiveShift`, `findActiveShiftForUser`, `listActiveShifts`, `recordSale`, `recordRefund`, `validateSupervisorPin`, `createAuthorizationRequest`, `approveAuthorization`) | `CashShiftController`, `ServiceSessionController` y `ExpenseController` (`/api/v1/finance/{shifts,service-sessions,expenses}`, `/shifts/history`, `/shifts/{id}/audit-detail`), `AuthorizationController` (`/api/v1/finance/authorizations`, `/validate-pin`, `/{id}/approve`, `/{id}/reject`) |
| **`modules.reporting`** | `ReportingPublicApi`, `TcpPrintRequest`, `TcpPrintResultDto` | `ReportingController` (`/api/v1/reporting/{templates,assignments,print/tcp}`) |
| **`modules.backoffice`** | Implementa `TenantEntitlementPort` + `BackofficeTelemetryListener` | `/api/v1/backoffice/**` (ver [02_backoffice_backend_api_spec.md](../backoffice/sdd/02_backoffice_backend_api_spec.md)) |
| **`modules.staff`** | `StaffPublicApi`, `StaffArchiveGuard` | `StaffController` (`/api/v1/staff`) — Directorio multi-vertical de colaboradores y Papelera `STAFF` (`ADR-0041`) |
| **`modules.scheduling`** | `SchedulingPublicApi`, `SchedulingStaffArchiveGuard` | `SchedulingController` (`/api/v1/scheduling/{disciplines,spaces,templates,calendar,occurrences}`) — Horarios híbridos y Papelera `SCHEDULING` (`ADR-0041`) |
| **`modules.compensation`** | `CompensationPublicApi`, `CompensationStaffArchiveGuard` | `CompensationController` (`/api/v1/compensation/{policies,evaluate,settlements}`) — Cruce Turnos×Asistencias deduplicadas y cortes (`ADR-0041`). `AttributionController` (`attribution-rule`, `attributions`, `discipline-warnings`) decide a qué disciplina cuenta cada ingreso (hexagonal, `TASK-1125`) y rechaza ajustes de períodos pagados (`TASK-1147`); las disciplinas de cada plan y los horarios de cada contrato viven en `modules.subscriptions` (`ContractDisciplinesApi`, `/subscription-plans/{id}/disciplines`, `/subscriptions/{id}/schedules`) |
| **`modules.analytics`** | *(Reportes screen-first `PB-103`)* | `AnalyticsReportController` (`/api/v1/reports/{access,coaches,stock}`) |

---

## 3. Catálogo Real de los 20 Parámetros (`modules.configuration`)

Definidos tipadamente en `SystemParameter.java` y enriquecidos con textos, opciones y ayuda contextual (`help.impact`, `help.example`) desde `backend/src/main/resources/config/parameters-catalog.json` ([ADR-0008](../adr/0008_unified_multilevel_parameter_system.md), [ADR-0025](../adr/0025_parameter_console_humanization_json_catalog_and_contextual_help.md)):

| Clave (`SystemParameter`) | Tipo | Ámbito | Default | Uso / Estado Real |
| :--- | :---: | :---: | :---: | :--- |
| `inventory.stockout_policy` | `ENUM` | `BRANCH` | `WARN_ALLOW` | Política al agotarse (`BLOCK`, `WARN_ALLOW`, `NOT_CONTROLLED`). `dishes.allow_negative_stock_override` gana a la sucursal y la sucursal a la empresa (`V70`, ADR-0045 §4.3) |
| `pos.display_dish_images` | `BOOLEAN` | `BRANCH` | `true` | Activo en `PosComponent` (vista `'grid'` vs `'compact'`) |
| `pos.default_order_mode` | `ENUM` | `BRANCH` | `DINE_IN` | Activo en `PosComponent` y presets onboarding (`DINE_IN`, `TAKEOUT`, `DELIVERY`, `SCHEDULED_PICKUP`) |
| `pos.allow_scheduled_pickup` | `BOOLEAN` | `BRANCH` | `true` | *Capacidad futura:* declarado en catálogo; `PosComponent` muestra `SCHEDULED_PICKUP` sin filtro condicional aún (`TASK-640`) |
| `pos.delivery_fee_enabled` | `BOOLEAN` | `BRANCH` | `false` | *Capacidad futura:* declarado en catálogo; `PosComponent` permite flete sin condicionarlo aún al parámetro (`TASK-640`) |
| `pos.delivery_fee_default` | `DOUBLE` | `BRANCH` | `0.00` | *Capacidad futura:* declarado en catálogo; pendiente de precarga en checkout `DELIVERY` (`TASK-640`) |
| `pos.cancellation_prepared_waste_policy` | `ENUM` | `BRANCH` | `ALLOW_AUTO_BUFFER_REUSE` | Activo en `OrderCancelledEvent` / `KardexService` (`ALLOW_AUTO_BUFFER_REUSE`, `STRICT_WASTE`, `ALLOW_BUFFER_REUSE`) |
| `finance.max_petty_cash_expense` | `DOUBLE` | `BRANCH` | `100.00` | Activo en `ExpenseService` (techo para gastos de gaveta sin autorización superior) |
| `finance.require_supervisor_pin_cancel` | `BOOLEAN` | `TENANT` | `true` | Activo en cancelación de comandas (`OrderServiceImpl`) |
| `finance.shift_opening_policy` | `ENUM` | `BRANCH` | `ALL_AUTHORIZED` | Activo en apertura de turno (`ALL_AUTHORIZED` \| `SUPERVISOR_ONLY`) |
| `finance.shift_concurrency_mode` | `ENUM` | `BRANCH` | `SINGLE_PER_BRANCH` | Activo (`SINGLE_PER_BRANCH` \| `INDIVIDUAL_PER_CASHIER`, [ADR-0016](../adr/0016_cash_control_separation_and_multi_cashier_shifts.md)) |
| `finance.expense_allow_self_approval` | `BOOLEAN` | `BRANCH` | `false` | Activo en `ExpenseService` (control dual de gastos) |
| `security.require_user_email` | `BOOLEAN` | `TENANT` | `true` | Activo en gestión de usuarios ERP |
| `security.enforce_password_change_on_reset` | `BOOLEAN` | `TENANT` | `true` | Activo en login/guard ERP para usuarios con `must_change_password` |
| `security.session_inactivity_timeout_minutes` | `INTEGER` | `TENANT` | `15` | *Capacidad futura:* seeded en onboarding y editable en consola; `IdleTimerService` usa default `30` min hasta cableado (`TASK-640`) |
| `company.currency` | `STRING` | `BRANCH` | `BOB` | Seeded en onboarding y configuración por sucursal |
| `company.timezone` | `STRING` | `BRANCH` | `America/La_Paz` | Identificador IANA por sucursal (`ADR-0006`) |
| `catalog.scope_mode` | `ENUM` | `TENANT` | `BRANCH_ISOLATED` | Activo en `CatalogServiceImpl` (`BRANCH_ISOLATED` \| `GLOBAL_SHARED`, [ADR-0030](../adr/0030_catalog_branch_isolation_by_default.md)) |
| `finance.auto_open_full_catalog_session` | `BOOLEAN` | `BRANCH` | `true` | Activo en `DailyMenuPublicApi.attachCashShiftToServiceSession` |

---

## 4. Capacidades Transaccionales Clave Implementadas

### 4.1 Jornadas de Servicio, Menús Diarios, Combos y Modificadores (`V4`, `V9`, `V11`, `V23`, `V24` — [ADR-0031](../adr/0031_branch_service_sessions_and_dynamic_combos.md))
- **Jornadas (`BranchServiceSession` en `branch_service_sessions`):** Desacopladas de `cash_shifts` para que administración configure el servicio del día (`FULL_CATALOG` o `DAILY_MENU`) compartido entre múltiples cajeros, con estados `CONFIGURED` $\rightarrow$ `ACTIVE` $\rightarrow$ `CLOSED`.
- **Menús Diarios y Cupos (`daily_menus`, `daily_menu_items`, `daily_menu_combos`, `shift_menu_items`):** Soportan `day_of_week` múltiple (`V24`), `allow_individual_sale`, `is_unlimited` (`V23`) y decremento atómico optimista (`@Version` + SQL condicional; lanza `ItemSoldOutException` HTTP 409).
- **Combos y Selecciones (`combos`, `combo_items`, `order_item_selections`):** Soportan renglones `FIXED`, `SPECIFIC_OPTIONS` y dinámicos `MENU_COURSE` por tiempo de comida, registrando las elecciones reales del cliente en `OrderItemSelection` (`order_item_selections`) para deducción exacta de inventario.
- **Modificadores y Estrategias de Inventario (`InventoryStrategyFactory` + `DeductionStrategy`):** `KardexService` deduce en `@ApplicationModuleListener` sobre `OrderPaidEvent` aplicando la estrategia del plato (`RECIPE_BOM_STRICT`, `DISH_AS_INVENTORY_UNIT`, `COMMERCIAL_NO_INVENTORY`), las reglas de saldo del tenant (`MANUAL_ISOLATED`, `AUTOMATIC_PERMISSIVE`, `AUTOMATIC_STRICT`) y el consumo de insumos de `order_item_modifiers`. *(Nota: la estrategia por plato se define en `POST/PUT /api/v1/catalog/dishes`, sin endpoint separado `PATCH /inventory-strategy`).*

- **Reintento de procesos fallidos (`TASK-1138`, `V65`, [ADR-0046](../adr/0046_failed_event_recovery.md)):** `core.recovery` registra los fallos de los oyentes de Inventario y Membresías y los reintenta hasta 5 veces. Consultas: `GET /api/v1/backoffice/observability/failed-processes`, `POST …/{id}/retry` y `GET /api/v1/inventory/pending-deductions`.

### 4.2 POS, Turnos, Arqueos, Cancelaciones e Imágenes (`V10`, `V12`–`V16`)
- **Invariante de Turno y Cajero:** `OrderServiceImpl` exige turno `OPEN` vía `FinancePublicApi.findActiveShift` (HTTP 409 `ShiftRequiredException`), persiste el usuario creador en **`orders.created_by`** (proyectado como `cashierId`/`cashierName` en `OrderDto`) e incorpora `orderType`, `customerName`, `customerPhone`, `deliveryAddress`, `deliveryFee` y `deliveryNotes`.
- **Autorizaciones y Cancelaciones:** `AuthorizationController` (`shift_authorizations`) valida PIN de supervisor (`app_users.pin_hash`) o gestiona cola remota para gastos y anulaciones (`OrderCancelledEvent` + `prepared_dish_buffer` / `WASTE_ADJUSTMENT` / `total_cash_refunds`).
- **Histórico de Turnos:** `GET /api/v1/finance/shifts/history` (JPA Specification segura ante filtros nulos, `TASK-626`) con conversión horaria de sucursal (`ADR-0006`) y `GET /api/v1/finance/shifts/{id}/audit-detail`.
  - **Supervisión de Ventas (`TASK-1128`, `V68`):** `POST /api/v1/finance/shifts/consolidate-balanced` consolida los turnos indicados que estén en revisión sin diferencia; cerrar la jornada hace lo mismo con los suyos. Abrir y cerrar la jornada (`/finance/service-sessions/open`, `/{id}/close` y `/catalog/service-sessions/configure`) exige `finance:shifts_supervisor`. El resumen de jornada incluye `configuredByName`.
  - **Alcance propio (`TASK-1126`):** sin `finance:shifts_supervisor` ni `finance:reports`, historial, detalle, resumen y auditoría se limitan a turnos abiertos o cerrados por el usuario; un turno ajeno responde `404`. `GET /api/v1/finance/shifts/mine?page&size` devuelve los cierres propios paginados.
- **Estados y cierre del turno (`TASK-1137`, `V64`, [ADR-0045](../adr/0045_shift_counter_reconciliation_and_warehouses.md)):** `OPEN → CLOSING → IN_REVIEW → CONSOLIDATED`, con `RETURNED` para corregir. `CashShift` (dominio) decide transiciones y propiedad; `expectedCash` y `difference` se ocultan hasta confirmar el conteo. `FinancePublicApi.findShiftForSale` bloquea la fila del turno y distingue ventas en vivo de las tardías. La jornada no cierra con turnos `OPEN`, `CLOSING` o `RETURNED`. Ver [estados](../project/architecture/04-behavior-and-flows/state_shift_and_expense_workflow.md).
- **Cuadre de mostrador (`TASK-1128` etapa 5, `V71`):** el conteo vive en `inventory.internal.countercount` (dominio `CounterCount`) y `finance` lo usa por `CounterReconciliationPort`, que `inventory` implementa; `finance` expone `ShiftCounterAccess`. `GET /api/v1/inventory/counter-counts/{shiftId}`, `PUT …/verification` (turno `OPEN`) y `PUT …/count` (en cierre o devuelto) con `{lines:[{itemId, quantity, zeroReason}]}`. Mientras se cierra, el servidor no envía esperado ni diferencias. Al consolidar se ajusta el inventario por la diferencia (`PHYSICAL_COUNT_ADJUSTMENT`), sin reemplazar el stock ni repetir lo que ya cubrió otro conteo. `POST /finance/shifts/{id}/return` admite `kind` `CASH` o `COUNTER`.
- **Extracción de almacén (`V72`):** `finance.api.ShiftRequestType` deja que otro módulo aporte un tipo de solicitud; `inventory.internal.extraction` aporta `WAREHOUSE_EXTRACTION` (`payload {sourceWarehouseId, lines:[{itemId, quantity}]}` en `POST /api/v1/finance/authorizations`) y ejecuta el traslado al escuchar `AuthorizationApprovedEvent`, dentro de la misma transacción. `GET /api/v1/inventory/extractions/options?branchId` entrega almacenes y cantidades sin costos. `kardex_movements` guarda `cash_shift_id` y `authorization_id`.
- **Reposición al abrir la jornada (`V73`):** `inventory.internal.replenishment` (hexagonal; Strategy en `InitialStockMode`). `GET /api/v1/inventory/replenishment/preview?branchId`, `GET|POST /sessions/{sessionId}` (`{branchId, skip}`; idempotente por jornada) y `GET|PUT /config?counterId`. Consulta la jornada por `finance.api.ServiceSessionAccess`. Los traslados llevan `kardex_movements.is_automatic`.
- **Mostradores propios (`V74`):** `cash_shifts.counter_id`, regla `finance.internal.domain.OwnCounters`, puertos `finance.api.SalesCounterDirectory` (lo implementa Inventario) y `SellingCounters` (lo implementa Caja). `GET /api/v1/finance/shifts/counters?branchId`; `counterId` opcional al abrir. En Inventario, `SalesCounters.sellingFrom` fija el mostrador durante la venta, la anulación y la consulta de disponibilidad.
- **Descuentos fallidos en la revisión:** `audit-detail` incluye `stockIncidents`; puerto `finance.api.ShiftStockIncidents`, que Inventario resuelve con `core.recovery.api.FailedProcessQueryApi.unresolvedOf`.
- **Motor de Autorizaciones (`BUG-1104`, `V63`):** un `AuthorizationActionHandler` por `request_type` (`ExpenseAuthHandler`, `OrderCancellationAuthHandler`, `SubscriptionUnpaidAuthHandler`) resuelve monto y efecto; un tipo sin handler se rechaza. Al aprobar se publica `AuthorizationApprovedEvent` (con `payload`) dentro de la misma transacción. `POST /api/v1/finance/authorizations/{id}/approve-with-pin` aprueba en la sesión del cajero. `closeShift` y `closeServiceSession` lanzan `BusinessRuleException` con conteo y tipos si hay `PENDING`; `catalog` ya no expone un cierre de jornada propio.
- **Imágenes y SKU:** `POST /api/v1/catalog/dishes/{id}/image` delega en `MediaStorageService` (`1 MB` máximo, `413 Payload Too Large` si excede) y `GET /api/v1/catalog/dishes/next-code` sugiere `${prefix}-${maxSeq + 1}`.
- **Onboarding (`OnboardingServiceImpl` / `OnboardingController`):** Soporta plantillas `FAST_FOOD`, `TRADITIONAL`, `CAFE`, `BAR`, `CAFE_BAR` y `EMPTY`; además `OnboardingController` expone `POST /api/v1/backoffice/tenants` delegando en `executeOnboarding(request, false)` para no marcar primer ingreso hasta el login real del restaurante (`V20`).
