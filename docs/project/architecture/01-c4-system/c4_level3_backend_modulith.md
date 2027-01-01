---
title: "C4 Nivel 3 - Componentes del Backend (Spring Modulith)"
category: "architecture"
level: "C4-L3"
tags: ["c4", "components", "spring-modulith", "java-25", "modulith", "events", "api-boundaries"]
last_updated: "2026-11-27"
status: "verified"
---

# C4 Nivel 3: Componentes del Backend (Spring Modulith)

El backend en Java 25 LTS y Spring Boot 4.1.x se estructura como un **Monolito Modular** verificado mediante `ApplicationModules.of(RestaurantApplication.class).verify()`. El paquete `core` está declarado como `ApplicationModule.Type.OPEN` para proveer infraestructura transversal, mientras los módulos bajo `modules.*` encapsulan sus repositorios e implementaciones dentro de `internal` y exponen únicamente interfaces, DTOs y eventos en `.api`.

## Diagrama de Módulos, Contratos `.api` y Eventos (Mermaid)

```mermaid
flowchart TB
    %% Módulos Core
    subgraph Core["Núcleo Transversal (core - Type.OPEN)"]
        CoreCommon["core.common\nTenant, Branch, GlobalExceptionHandler\nShiftRequiredException, ItemSoldOutException"]
        CoreSecurity["core.security\nSecurityConfig, JwtAuthenticationFilter\nAuthController, UserController, RoleController, ProfileController\nRoleManagementServiceImpl, UserManagementServiceImpl\n.api: UserPublicApi, RolePublicApi, SessionPublicApi"]
        CoreConfig["core.config\nPlatformSetting, TenantSetting, BranchSetting\n.api: BranchConfigService, TenantConfigService, PlatformSettingsService"]
        CoreEntitlements["core.entitlements\nTenantEntitlementServiceImpl (Cache ConcurrentHashMap)\n.api: TenantEntitlementService, TenantEntitlementPort"]
        CoreStorage["core.storage\nMediaStorageServiceImpl (LocalStorageStrategy / S3CompatibleStorageStrategy)\n.api: MediaStorageService"]
        CoreRecovery["core.recovery\nHexagonal: reintento de procesos fallidos\nRecoveryScheduler\n.api: ProcessRecovery, FailedProcessQueryApi"]
    end

    %% Módulos de Negocio
    subgraph BusinessModules["Módulos de Dominio (modules.*)"]
        Company["modules.company\nCompanyController, BranchController, OnboardingController\nOnboardingServiceImpl, BranchServiceImpl\n.api: CompanyPublicApi, BranchPublicApi, OnboardingPublicApi\nEvent: TenantOnboardedEvent"]
        Configuration["modules.configuration\nConfigurationController, ConfigurationServiceImpl\nCascadingParameterResolver, SystemParameterCatalog (20 params)\n.api: ConfigurationPublicApi\nEvent: ParameterUpdatedEvent"]
        Catalog["modules.catalog\nCatalogController, DailyMenuController\nCatalogServiceImpl, DailyMenuServiceImpl\n.api: CatalogPublicApi, DailyMenuPublicApi"]
        POS["modules.pos\nOrderController, PromotionController\nOrderServiceImpl, PromotionService, PromotionEngine\n.api: PosPublicApi\nEvents: OrderPaidEvent, OrderCancelledEvent"]
        Inventory["modules.inventory\nInventoryController, InventoryEventListener, KardexService\nInventoryStrategyFactory + DeductionStrategy legado\n.api: InventoryPublicApi"]
        Finance["modules.finance\nHexagonal: turno, jornada y autorizaciones\n(domain · application · infrastructure)\nExpenseController, ExpenseService\n.api: FinancePublicApi"]
        Customers["modules.customers\nCustomerController, CustomerServiceImpl\n.api: CustomerPublicApi\nEvent: CustomerCreatedEvent"]
        Subscriptions["modules.subscriptions\nSubscriptionPlanController, CustomerSubscriptionController, AccessControlController\nCheckInPolicyEngine, SubscriptionStateEngine, AccessLiveStreamService (SSE)\n.api: SubscriptionPublicApi\nEvent: AccessCheckInRecordedEvent"]
        Staff["modules.staff\nStaffController, StaffServiceImpl, StaffRecycleBinContributor\n.api: StaffPublicApi, StaffArchiveGuard"]
        Scheduling["modules.scheduling\nSchedulingController, SchedulingServiceImpl, ScheduleCalendarProjector\nSchedulingStaffArchiveGuard, SchedulingRecycleBinContributor\n.api: SchedulingPublicApi"]
        Compensation["modules.compensation\nCompensationController, CompensationServiceImpl\nAttendanceDeduplicator, ShiftAttendanceEvaluator, CompensationCalculator\n.api: CompensationPublicApi"]
        Analytics["modules.analytics\nAnalyticsReportController, AnalyticsReportService"]
        Backoffice["modules.backoffice\nPlatformAuthController, BackofficeTenantController\nSubscriptionPlanController, TenantSubscriptionController\nBackofficeTelemetryListener, TenantEntitlementPortImpl"]
    end

    %% Relaciones síncronas por .api y Ports
    POS -->|"recordSale / validateOpenShift\n(FinancePublicApi)"| Finance
    POS -->|"checkDishAvailability / decrementQuota\n(DailyMenuPublicApi, CatalogPublicApi)"| Catalog
    POS -->|"getParameter / allowNegativeStock\n(ConfigurationPublicApi)"| Configuration
    POS -->|"assertPosAndShiftOperationsAllowed\n(TenantEntitlementService)"| CoreEntitlements

    Finance -->|"getParameter / shift mode\n(ConfigurationPublicApi)"| Configuration
    Finance -->|"resolveDailyMenuForShift\n(DailyMenuPublicApi)"| Catalog
    Finance -->|"validatePin / user lookup\n(UserPublicApi)"| CoreSecurity
    Finance -->|"assertPosAndShiftOperationsAllowed\n(TenantEntitlementService)"| CoreEntitlements

    Catalog -->|"uploadDishImage\n(MediaStorageService)"| CoreStorage
    Catalog -->|"branch lookup / settings\n(BranchPublicApi)"| Company
    Catalog -->|"parameters\n(ConfigurationPublicApi)"| Configuration

    Company -->|"createAdmin / roles\n(UserPublicApi, RolePublicApi)"| CoreSecurity
    Company -->|"assertQuota(MAX_BRANCHES)\n(TenantEntitlementService)"| CoreEntitlements

    Configuration -->|"PasswordChangePolicyPort"| CoreSecurity
    Backoffice -->|"TenantEntitlementPort\nOnboardingPublicApi"| CoreEntitlements
    Backoffice -->|"provisionTenantFromBackoffice\n(OnboardingPublicApi)"| Company
    Backoffice -->|"testStorageConnection\n(MediaStorageService)"| CoreStorage
    Backoffice -->|"PlatformSettingsService"| CoreConfig
    Backoffice -->|"FailedProcessQueryApi"| CoreRecovery
    Inventory -->|"ProcessRecovery / FailedProcessQueryApi"| CoreRecovery
    Subscriptions -->|"ProcessRecovery"| CoreRecovery

    %% Eventos Asíncronos Persistentes (Spring Modulith Outbox)
    POS -.->|"OrderPaidEvent\n(@ApplicationModuleListener)"| Inventory
    POS -.->|"OrderCancelledEvent\n(@ApplicationModuleListener)"| Inventory
    POS -.->|"OrderPaidEvent\n(@ApplicationModuleListener)"| Backoffice
    POS -.->|"OrderPaidEvent / OrderCancelledEvent\n(@ApplicationModuleListener)"| Subscriptions
    Customers -.->|"CustomerCreatedEvent\n(@ApplicationModuleListener)"| Subscriptions
    Company -.->|"TenantOnboardedEvent\n(@ApplicationModuleListener)"| Subscriptions
    Subscriptions -->|"CustomerPublicApi"| Customers
    Subscriptions -->|"BranchPublicApi / ConfigurationPublicApi"| Company
    Staff -->|"UserPublicApi"| CoreSecurity
    Scheduling -->|"StaffPublicApi / StaffArchiveGuard"| Staff
    Scheduling -->|"BranchPublicApi"| Company
    Compensation -->|"StaffPublicApi / StaffArchiveGuard"| Staff
    Compensation -->|"SchedulingPublicApi"| Scheduling
    Compensation -->|"SubscriptionPublicApi / ContractDisciplinesApi"| Subscriptions
    Compensation -->|"BranchPublicApi / ConfigurationPublicApi"| Company
    Analytics -->|"SubscriptionPublicApi / CompensationPublicApi / InventoryPublicApi"| Compensation
    Backoffice -.->|"TenantEntitlementChangedEvent"| CoreEntitlements
    Configuration -.->|"ParameterUpdatedEvent"| CoreSecurity
```

> [!NOTE]
> `FinanceEventListener` en `modules.finance.internal` se encuentra marcado `@Deprecated`: las ventas del POS invocan `FinancePublicApi.recordSale(...)` de manera **síncrona** dentro de la transacción de `OrderServiceImpl` para garantizar que los acumulados del turno reflejen el cobro al instante, mientras que la deducción de Kardex y la telemetría Backoffice se ejecutan vía `@ApplicationModuleListener` sobre la tabla transaccional `event_publication`.

## Arquitectura Interna de Estrategias de Inventario (`modules.inventory`)

El módulo de inventario combina la comprobación global de aislamiento manual con una fábrica de estrategias por plato (`InventoryStrategy`) y un juego heredado de estrategias por parámetro:

1. **`KardexService.processOrderDeduction`**:
   - Resuelve la política al agotarse (`StockOutPolicySource`: sucursal o empresa) y el ajuste de cada producto; con `NOT_CONTROLLED` no descuenta.
   - Las ventas descuentan solo del mostrador; los almacenes se surten con traslados (`warehouse`, `V69`).
   - En caso contrario, delega cada ítem/componente/modificador en `InventoryStrategyFactory`, evaluando el `InventoryStrategy` del plato:
     - `RECIPE_BOM_STRICT`: descuenta ingredientes según la receta (`dish_recipes`) en `branch_stock` del mostrador; si no alcanza, la política decide entre bloquear o permitir el saldo negativo.
     - `DISH_AS_INVENTORY_UNIT`: descuenta stock directo del plato (`branch_stock.dish_id`) por unidad vendida sin desglosar receta.
     - `COMMERCIAL_NO_INVENTORY`: productos comerciales/servicios que no afectan Kardex ni validan existencias.
   - Las clases heredadas `DeductionStrategy` no intervienen en el flujo de eventos.
   - Cuadra el mostrador de cada turno (`countercount`, `V71`): implementa `CounterReconciliationPort` de `finance` y ajusta por diferencia al consolidar.
   - Extracción de almacén (`extraction`, `V72`): aporta el tipo `WAREHOUSE_EXTRACTION` al motor de autorizaciones de `finance` y traslada al aprobarse.
   - Reposición al abrir la jornada (`replenishment`, `V73`): completa los mostradores desde los almacenes; consulta la jornada por `finance.api.ServiceSessionAccess`.
   - Mostradores propios (`V74`): Inventario implementa `finance.api.SalesCounterDirectory` y consulta `finance.api.SellingCounters` para vender desde el mostrador del turno.
2. **`KardexService.processOrderCancellation`**: Al recibir `OrderCancelledEvent`, reincorpora stock (`CANCELLATION_REVERSAL`), envía platos preparados al `prepared_dish_buffer` (`BUFFER_RETURN`) o registra `WASTE_ADJUSTMENT` según el motivo y política de merma elegida al cancelar.

## Árbol Real de Paquetes (`com.restaurant.app`)

```text
com.restaurant.app
├── RestaurantApplication.java
├── core
│   ├── audit
│   ├── common
│   │   ├── dto / exception (ShiftRequiredException, InsufficientStockException, ItemSoldOutException...)
│   │   ├── entity (Tenant, Branch, BaseTenantEntity, BaseBranchEntity)
│   │   ├── repository (TenantRepository, BranchRepository)
│   │   └── GlobalExceptionHandler, DataInitializer, WebConfig
│   ├── config
│   │   ├── api (BranchConfigService, TenantConfigService, PlatformSettingsService, PlatformSettingDto)
│   │   └── internal (PlatformSetting, TenantSetting, BranchSetting, FlywayConfig, *Impl)
│   ├── entitlements
│   │   ├── api (TenantEntitlementService, TenantEntitlementPort, TenantEntitlementChangedEvent, QuotaResource...)
│   │   └── internal (TenantEntitlementServiceImpl)
│   ├── security
│   │   ├── api (UserPublicApi, RolePublicApi, SessionPublicApi, PasswordChangePolicyPort, DTOs)
│   │   ├── config (SecurityConfig, JwtAuthenticationFilter, JwtService, TenantContextHolder)
│   │   ├── model / repository (AppUser, Role, RolePermission, UserBranch, RefreshToken, SystemPermissions)
│   │   └── internal (AuthController, AuthService, UserController, RoleController, ProfileController,
│   │                 UserManagementServiceImpl, RoleManagementServiceImpl, SessionServiceImpl)
│   └── storage
│       ├── api (MediaStorageService, StorageProviderType, StorageConnectionTestResult)
│       └── internal (MediaStorageServiceImpl, LocalStorageStrategy, S3CompatibleStorageStrategy, MediaValidationSupport)
└── modules
    ├── analytics (AnalyticsReportController, AnalyticsReportService)
    ├── compensation
    │   ├── api (CompensationPublicApi, CompensationMode, SettlementStatus, DTOs)
    │   └── internal (domain/application/infrastructure: atribución de ingresos `TASK-1125`;
    │                 CompensationController, CompensationServiceImpl, AttendanceDeduplicator,
    │                 ShiftAttendanceEvaluator, CompensationCalculator, CompensationStaffArchiveGuard,
    │                 entity: StaffCompensationPolicy, StaffSettlementBatch, StaffSettlementItem)
    ├── scheduling
    │   ├── api (SchedulingPublicApi, DisciplineMode, ShiftCoverageStatus, DTOs)
    │   └── internal (SchedulingController, SchedulingServiceImpl, ScheduleCalendarProjector,
    │                 SchedulingStaffArchiveGuard, SchedulingRecycleBinContributor,
    │                 entity: Discipline, ScheduleSpace, ShiftTemplate, ShiftOccurrence)
    ├── staff
    │   ├── api (StaffPublicApi, StaffArchiveGuard, StaffCategory, EngagementType, StaffStatus, DTOs)
    │   └── internal (StaffController, StaffServiceImpl, StaffRecycleBinContributor, entity: StaffMember)
    ├── backoffice
    │   └── internal (BackofficeSecurityConfig, PlatformAuthController, PlatformAdminController,
    │                 BackofficeTenantController, SubscriptionPlanController, TenantSubscriptionController,
    │                 BackofficeOperationsController, BackofficeTelemetryListener, TenantEntitlementPortImpl,
    │                 TenantUsageSnapshotReader, PlatformBootstrapInitializer, SubscriptionPlanBootstrapInitializer,
    │                 entity: PlatformAdmin, PlatformRefreshToken, SubscriptionPlan, TenantSubscription,
    │                 SubscriptionCharge, SubscriptionPayment, TenantDailyTelemetry, PlatformAuditLog)
    ├── catalog
    │   ├── api (CatalogPublicApi, DailyMenuPublicApi, CourseType, InventoryStrategy, PriceMode, DTOs)
    │   └── internal (CatalogController, DailyMenuController, CatalogServiceImpl, DailyMenuServiceImpl,
    │                 CatalogDataInitializer, entity: Category, Ingredient, Dish, DishRecipe, BranchDish,
    │                 Combo, ComboItem, ComboItemOption, ModifierGroup, Modifier, DailyMenu, DailyMenuItem,
    │                 DailyMenuCombo, BranchServiceSession, ShiftMenuAssignment, ShiftMenuItem, ShiftMenuQuotaAdjustment)
    ├── company
    │   ├── api (CompanyPublicApi, BranchPublicApi, OnboardingPublicApi, TenantOnboardedEvent, DTOs)
    │   └── internal (CompanyController, BranchController, OnboardingController, *ServiceImpl)
    ├── configuration
    │   ├── api (ConfigurationPublicApi, SystemParameter [20 enums], ParameterUpdatedEvent, DTOs)
    │   └── internal (ConfigurationController, ConfigurationServiceImpl, CascadingParameterResolver,
    │                 ParameterCacheService, SystemParameterCatalog, SecurityPasswordPolicyAdapter, SystemParameterValue)
    ├── finance
    │   ├── api (FinancePublicApi, DTOs)
    │   └── internal (ExpenseController, ExpenseService, ShiftExpensesAdapter, FinanceDataInitializer)
    │       ├── domain (CashShift, ShiftAuthorization, SalesByMethod, AuditedSales; Java puro)
    │       ├── application (ShiftLifecycleService, ShiftMovementService, ShiftQueryService,
    │       │                ServiceSessionService, ShiftAuthorizationService, FinanceServiceImpl y puertos)
    │       └── infrastructure (CashShiftController, ServiceSessionController, AuthorizationController,
    │                           almacenes JPA, lector JDBC de ventas y clientes de otros módulos)
    ├── inventory
    │   ├── api (InventoryPublicApi, DTOs)
    │   └── internal (InventoryController, InventoryEventListener, KardexService, InventoryStrategyFactory,
    │                 strategy: InventoryDeductionStrategy, RecipeBomStrictStrategy, DishAsInventoryUnitStrategy,
    │                 CommercialNoInventoryStrategy, DeductionStrategy, ManualIsolatedStrategy,
    │                 AutomaticPermissiveStrategy, AutomaticStrictStrategy,
    │                 entity: BranchStock, KardexMovement, PreparedDishBuffer)
    └── pos
        ├── api (PosPublicApi, OrderPaidEvent, OrderCancelledEvent, DTOs)
        └── internal (OrderController, PromotionController, OrderServiceImpl, PromotionService, PromotionEngine,
                      entity: Order, OrderItem, OrderItemModifier, OrderItemSelection, Promotion, PromotionBranch)
```

## Gobernanza Arquitectónica y Enlaces

- [Gobernanza Arquitectónica del Repositorio](../../../../.agents/rules/architectural-governance.md)
- [Skill: Patrones Spring Modulith](../../../../.agents/skills/spring-modulith-patterns/SKILL.md)
- [C4 Nivel 2: Contenedores](./c4_level2_containers.md)
- [C4 Nivel 3: Frontend Angular](./c4_level3_frontend_angular.md)
- [C4 Backoffice System](../../../backoffice/architecture/c4_backoffice_system.md)
- [Modelo de Dominio Java](../02-domain-and-data/domain_model.md)
- [ADR-0001: Monolito Modular Spring Modulith](../../../adr/0001_spring_modulith_monolith.md)
- [ADR-0028: Almacenamiento Agnóstico de Medios y Platform Settings](../../../adr/0028_agnostic_media_storage_and_platform_settings.md)
- [ADR-0029: Suscripciones, Cuotas y Telemetría Backoffice](../../../adr/0029_backoffice_subscriptions_quotas_and_telemetry.md)
