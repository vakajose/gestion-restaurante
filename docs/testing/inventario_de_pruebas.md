---
title: "Inventario Maestro de Pruebas y Matriz de Regresión"
category: "testing"
tags:
  - testing
  - qa
  - e2e
  - uat
  - regression
  - test-cases
last_updated: "2026-12-22"
status: "active"
---

# 🧪 Inventario Maestro de Pruebas y Matriz de Regresión

> ⬅️ **Navegación:** [Bóveda de Pruebas](./README.md) | [Detalle de Flujos y UAT](./casos_uat_y_regresion.md) | [Guía E2E Playwright](./e2e-testing-guide.md) | [Auditoría OWASP Sprint 8](../security/owasp_sprint8_audit.md) | [Observaciones y Hallazgos](../observaciones_y_hallazgos.md)

Este documento es el **índice maestro vivo** de todas las pruebas del sistema (`develop` Sprint 10, migraciones **`V1`–`V59`**), categorizado por **Aplicación / Módulo**, **Nivel (N1–N4 según ADR-0017)** y con el registro completo de todas las suites ejecutables del repositorio.

---

## 1. Protocolo Obligatorio de Calidad (Checklist de Entrega)

1. **Backend 100% Verde:** `cd backend && ./mvnw -B clean test spotbugs:check -Psecurity` (**`426` `@Test` ejecutados**, `0` fallos/errores/omitidos; incluye `RestaurantModularityTests` con `4` verificaciones ArchUnit, `FlywayMigrationTest` `V1`–`V59` con `31` pruebas, `PasswordResetIntegrationTest` con `3`, `OnboardingIntegrationTests` con `9`, `MailCredentialCryptoTest`, `SafeMailTemplateRendererTest`, `MailEngineIntegrationTest`, `BackofficeMailControllerIntegrationTest`, `DatabaseHousekeepingServiceTest`, `StaffMemberIntegrationTest`, `ScheduleCalendarProjectorTest`, `SchedulingIntegrationTest`, `AttendanceDeduplicatorTest`, `CompensationIntegrationTest`, `ActuatorMetricsSecurityIntegrationTest`, `AccessLiveStreamServiceTest` con `3` pruebas de sincronización SSE post-commit sin deadlocks Modulith, `DailyMenuServiceUnlimitedQuotaTest` con `2` pruebas de incremento atómico sin contención `@Version` en ítems ilimitados, `Wave3LifecycleIntegrationTest` con `4`, `Wave2LifecycleIntegrationTest` con `5`, `SelectiveCaffeineCacheIntegrationTest` con `3` pruebas y `16` cachés Caffeine acotadas, `MenuAndRbacCacheIntegrationTest` con `5` pruebas `0` SQL en warm cache + `AFTER_COMMIT` + `REVOKE` + `ETag`/`304`, `CentralRecycleBinAndRbacIntegrationTest` con `4`, `VerticalProfileMenuContractTest` con `3`, `Wave1LifecycleLeakTest`, `Wave1LifecycleImpactTest`, `Wave1LifecycleExecutionIntegrationTest`, `ReportingServiceTest`, `SystemParameterCatalogTest` con `47` parámetros incluidos `scheduling.attendance_dedup_minutes` y `staff.attendance_enforcement_mode`, `ConfigurationServiceTest` con `7`, `PaymentSplitResolverTest` con `8`, `PosIntegrationTest` con `9`, `CashShiftServiceTest` con `12`, `AnalyticsReportsIntegrationTest` con `2`, `GlobalExceptionHandlerTest` con `13`, `HttpHardeningIntegrationTest`, `CustomerIntegrationTest`, `AgnosticPosAndCatalogIntegrationTest` con `5`, `DailyMenuAndServiceSessionIntegrationTests` con `7`, `DynamicComboCategoryAndFullMenuIntegrationTests` con `5`, `SubscriptionDomainEngineTest`, `SubscriptionsAndAccessIntegrationTest`, `BackofficeVerticalIntegrationTest` con `4`, `ComboIntegrationTests` con `3`, y SpotBugs/FindSecBugs con `0` bugs y `0` errores).
2. **ERP Frontend 100% Verde:** `cd frontend && npm run lint && npm test -- --watch=false && npm run build` (**`89` archivos `.spec.ts` / `730` casos de prueba**; `gym-views.spec.ts` `19/19`, `kiosk.component.spec.ts` `6/6` en verde).
3. **Backoffice Frontend 100% Verde:** `cd backoffice-frontend && npm run lint && npm test -- --run && npm run build` (**`19` archivos `.test.*` / `45` tests**).
4. **Regresión E2E Playwright:** `./scripts/run-e2e.sh` (soporta `E2E_BASE_URL=http://app.localhost`) / `cd frontend && npx playwright test --list` (**`11` archivos `.spec.ts` / `45` tests + `7` Page Objects**, cero `waitForTimeout`/`sleep`; ver [`e2e-testing-guide.md`](./e2e-testing-guide.md)). Suite multi-vertical + Gym + Sprint 10 (`sprint8-multivertical.spec.ts`, `sprint9b-gym.spec.ts`, `sprint10-operations.spec.ts`) certificada en vivo contra `testing-local` PostgreSQL 16 (`V1`–`V47`) + Chromium (**`5/5` PASS**, `0` 5xx, `0` `pageerror`); las suites legacy con atajos demo (`auth.spec.ts`, `pos.spec.ts`, `shift-lifecycle.spec.ts`, `sprint5-journey.spec.ts`, `sprint7-8-operations.spec.ts`, `catalog.spec.ts`, `finance.spec.ts`, `inventory.spec.ts`) requieren perfil `dev` por ocultamiento de `demo-admin-btn` en producción (`TASK-612`).
5. **DevSecOps & SCA:** `./scripts/security/run-security-scan.sh --quick` (`failures=0`, `0` secretos, non-root Dockerfiles).
6. **Diagramas Manuales `/diagram-design`:** `self_check.py --offline` y `verify_geometry.py` (`3/3` diagramas en `docs/manuals/gimnasio/diagrams/*.html`, `0` hallazgos).
7. **Sincronización:** Toda prueba nueva o UAT validada queda catalogada en la matriz inferior.

---

## 2. Matriz Categorizada por Aplicación y Módulo

### 2.1 ERP — Autenticación, Sesiones, Perfil, Sucursales y Onboarding

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-AUTH-001** | N4 (E2E) | Carga inicial, branding y formulario de login | ✅ Automatizado | `frontend/e2e/auth.spec.ts` |
| **TC-AUTH-002** | N4 (E2E) | Alternancia de tema Claro / Oscuro (`ThemeService`) | ✅ Automatizado | `frontend/e2e/auth.spec.ts` |
| **TC-AUTH-003** | N4 (E2E) | Redirección por rol `ADMIN_TENANT` a `/company` | ✅ Automatizado | `frontend/e2e/auth.spec.ts` |
| **TC-AUTH-004** | N4 (E2E) | Redirección por rol `CASHIER` directo al POS (`/pos`) | ✅ Automatizado | `frontend/e2e/auth.spec.ts` |
| **TC-AUTH-005** | N3 / N4 | Login calificado por tenant, JWT, rotación *Refresh Token* y *Silent Refresh* | ✅ N3 / ⚠️ N4 Legacy | `AuthIntegrationTests.java`, `JwtServiceTest.java`, `SessionLifecycleIntegrationTests.java`, `auth.service.spec.ts`, `auth.interceptor.spec.ts` |
| **TC-AUTH-006** | N2 / N3 | Perfil autoservicio, humanización de personal y PIN (`TASK-509`) | ✅ Automatizado | `UserIntegrationTests.java`, `UserManagementAdminResetTest.java`, `profile.component.spec.ts`, `users.component.spec.ts`, `user.service.spec.ts` |
| **TC-AUTH-007** | N2 (Comp) | Ocultar atajos demo y prellenado fuera de `dev` (`TASK-612`) | ✅ Automatizado | `login.component.spec.ts` |
| **TC-AUTH-008** | N2 / N3 | Confirmación de contraseña en `/onboarding` (`TASK-621`) y alta atómica de empresa | ✅ Automatizado | `OnboardingIntegrationTests.java`, `onboarding.component.spec.ts`, `onboarding.service.spec.ts` |
| **TC-SEC-004** | N2 / N3 | Bloqueo/redirección `mustChangePassword` en rutas ERP y parámetro `security.enforce_password_change_on_reset` (`TASK-628`) | ✅ Automatizado | `UserIntegrationTests.java`, `auth.guard.spec.ts`, `SystemParameterCatalogTest.java` |
| **TC-SEC-005** | N2 / N3 | Políticas condicionales de email en usuarios (`security.require_user_email`), RBAC sidebar y `anyPermissions` (`82ecd5e`) | ✅ Automatizado | `RbacDynamicRolesIntegrationTests.java`, `auth.guard.spec.ts`, `has-privilege.directive.spec.ts`, `app.component.spec.ts`, `users.component.spec.ts` |
| **TC-BRANCH-001** | N2 / N3 | Gestión de empresa/sucursales y cambio reactivo sin recargar navegador (`TASK-202`, `TASK-614`) | ✅ Automatizado | `CompanyIntegrationTests.java`, `company.service.spec.ts`, `company.component.spec.ts`, `branch-context.service.spec.ts` |
| **TC-ONB-001** | N3 / N4 | Wizard 3 pasos, slug, preset ciudad y alta atómica | ✅ N3 / ⚠️ N4 Legacy | `OnboardingIntegrationTests.java`, `onboarding.component.spec.ts` |
| **TC-TOUR-001** | N2 / N4 | Product Tour interactivo post-onboarding | ✅ N2 / ⚠️ N4 Legacy | `product-tour.component.spec.ts`, `onboarding-tour.service.spec.ts` |

### 2.2 ERP — Catálogo, Menús Diarios, Sesiones de Servicio, Emojis, SKU e Imágenes

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-CAT-001** | N4 (E2E) | Navegación entre pestañas Platos, Insumos y Categorías | ✅ Automatizado | `frontend/e2e/catalog.spec.ts` |
| **TC-CAT-002** | N4 (E2E) | Listado de platos del menú con precios base | ✅ Automatizado | `frontend/e2e/catalog.spec.ts` |
| **TC-CAT-003** | N4 (E2E) | Insumos base y categorías asociadas | ✅ Automatizado | `frontend/e2e/catalog.spec.ts` |
| **TC-CAT-004** | N3 (Integr) | Contratos públicos `.api` de catálogo, combos base e inicialización | ✅ Automatizado | `CatalogPublicApiTest.java`, `ComboIntegrationTests.java`, `CatalogDataInitializerTest.java` |
| **TC-CAT-005** | N2 / N3 | Catálogo visual, recorte WebP 4:3, almacenamiento `core.storage` y resolución cross-origin (`TASK-506`, `TASK-629`) | ✅ Automatizado | `MediaStorageServiceTest.java`, `CatalogIntegrationTest.java`, `api-base-url.interceptor.spec.ts`, `image-cropper-modal.component.spec.ts`, `catalog.component.spec.ts` |
| **TC-CAT-006** | N2 / N3 | Asistente SKU secuencial, `<app-emoji-picker>`, prefijo y normalización SSOT `resolveCategoryEmoji` (`TASK-507`, `BUG-1018`) | ✅ Automatizado | `CatalogIntegrationTest.java`, `emoji-picker.component.spec.ts`, `category-icon.utils.spec.ts`, `catalog.component.spec.ts`, `catalog.service.spec.ts` |
| **TC-CAT-007** | N2 / N3 | Edición de platos/categorías, aislamiento `catalog.scope_mode` por sucursal, clonado destino y CRUD seguro de insumos (`TASK-631`, `TASK-632`, `TASK-635`) | ✅ Automatizado | `CatalogIntegrationTest.java`, `catalog.component.spec.ts`, `catalog.service.spec.ts` |
| **TC-MENU-001** | N2 / N3 | Plantillas de Menú del Día en `/catalog/menus` con tiempos y múltiples días (`V24`) | ✅ Automatizado | `DailyMenuServiceTest.java`, `DailyMenuAndServiceSessionIntegrationTests.java`, `daily-menus.component.spec.ts` |
| **TC-MENU-002** | N4 (E2E) | Instanciación de Menú Diario al turno con cupos | ✅ Automatizado | `frontend/e2e/shift-lifecycle.spec.ts`, `ShiftMenuInstantiationTest.java` |
| **TC-MENU-003** | N4 (E2E) | Decremento atómico de cupos y badge `AGOTADO` en POS | ✅ Automatizado | `frontend/e2e/shift-lifecycle.spec.ts`, `AtomicQuotaEnforcementTest.java` |
| **TC-MENU-004** | N3 (Integr) | Ampliación supervisada de cupos en vivo con trazabilidad | ✅ Automatizado | `QuotaAdjustmentTest.java` |
| **TC-MENU-005** | N2 / N3 | Jornada de Sucursal compartida (`branch_service_sessions`), combos `MENU_COURSE`, `is_unlimited`, `allow_individual_sale` y `order_item_selections` (`TASK-634`) | ✅ Automatizado | `DailyMenuAndServiceSessionIntegrationTests.java`, `catalog.component.spec.ts`, `daily-menus.component.spec.ts`, `pos.component.spec.ts` |

### 2.3 ERP — Ventas (POS), Modificadores, Modalidades, Promociones y Offline

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-POS-001** | N4 (E2E) | Conectividad en línea y catálogo visible | ✅ Automatizado | `frontend/e2e/pos.spec.ts` |
| **TC-POS-002** | N4 (E2E) | Adición de plato a comanda y cálculo dinámico | ✅ Automatizado | `frontend/e2e/pos.spec.ts` |
| **TC-POS-003** | N4 (E2E) | Selección de modificadores y extras con recargo (`TASK-210`) | ✅ Automatizado | `frontend/e2e/pos.spec.ts` |
| **TC-POS-004** | N4 (E2E) | Cobro en efectivo con cambio y emisión de ticket `T-` | ✅ Automatizado | `frontend/e2e/pos.spec.ts` |
| **TC-POS-005** | N2 / N4 | Venta en Modo Offline (Dexie.js DAL) y sincronización idempotente | ✅ Automatizado | `frontend/e2e/pos.spec.ts`, `repositories.spec.ts` |
| **TC-POS-006** | N3 (Integr) | Invariante de turno en backend (HTTP 409 `SHIFT_REQUIRED_ERROR`) | ✅ Automatizado | `PosIntegrationTest.java` |
| **TC-POS-007** | N2 (Comp) | Bloqueo reactivo POS ante caja cerrada y CTA apertura | ✅ Automatizado | `pos.component.spec.ts` |
| **TC-POS-008** | N2 (Comp) | Ergonomía silenciosa móvil, Bottom Sheet y barra ámbar condicional offline | ✅ Automatizado | `pos.component.spec.ts`, `bottom-sheet.component.spec.ts` |
| **TC-POS-009** | N2 (Comp) | Trazabilidad de cajero, cambio calculado (`changeAmount`) y hora local en comprobante (`TASK-403`, `82ecd5e`) | ✅ Automatizado | `pos.component.spec.ts` |
| **TC-POS-010** | N4 (E2E) | Bloqueo reactivo de catálogo y carrito sin turno activo | ✅ Automatizado | `frontend/e2e/shift-lifecycle.spec.ts` |
| **TC-POS-011** | N4 (E2E) | Apertura rápida de turno desde modal directo en POS | ✅ Automatizado | `frontend/e2e/shift-lifecycle.spec.ts` |
| **TC-POS-012** | N1 / N2 / N3 | Modalidades (`DINE_IN`, `TAKEOUT`, `DELIVERY`, `SCHEDULED_PICKUP`) y *delivery fee* | ✅ Automatizado | `PosServiceTest.java`, `pos.component.spec.ts`, `pos.service.spec.ts` |
| **TC-POS-013** | N3 (Integr) | Cancelación de pedidos, reintegro de gaveta y mermas (`TASK-504`) | ✅ Automatizado | `OrderCancellationIntegrationTests.java`, `KardexServiceTest.java` |
| **TC-POS-014** | N2 (Comp) | Cola de autorizaciones (`<app-authorization-queue>`) y PIN táctil | ✅ Automatizado | `authorization-queue.component.spec.ts`, `cash-control.component.spec.ts` |
| **TC-POS-015** | N2 (Comp) | Advertencia y doble confirmación de apertura sin platos (`TASK-627`) | ✅ Automatizado | `pos.component.spec.ts` |
| **TC-POS-016** | N3 (Integr) | Motor de promociones temporales (`Happy Hour`) por huso local de sucursal | ✅ Automatizado | `PromotionIntegrationTests.java` |
| **TC-MOD-001** | N3 (Integr) | Venta con modificadores físicos y deducción `SALE_CONSUMPTION` | ✅ Automatizado | `ModifierIntegrationTests.java` |
| **TC-MOD-002** | N2 (Comp) | Selector de modificadores, notas cocina y líneas separadas | ✅ Automatizado | `pos.component.spec.ts`, `pos.service.spec.ts` |
| **TC-MOB-001** | N2 / N4 | POS móvil 390px, lista compacta y Bottom Sheet | ✅ N2 / ⚠️ N4 Legacy | `bottom-sheet.component.spec.ts`, `pos.component.spec.ts` |

### 2.4 ERP — Control de Caja, Turnos, Gastos y Finanzas

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-FLOW-001..005** | N4 (E2E) | Ciclo completo: apertura $\rightarrow$ venta $\rightarrow$ gasto $\rightarrow$ aprobación $\rightarrow$ arqueo/cierre | ✅ Automatizado | `frontend/e2e/shift-lifecycle.spec.ts` |
| **TC-FIN-001..004** | N4 (E2E) | KPIs de turno, desglose, registro de gasto y modal arqueo | ✅ Automatizado | `frontend/e2e/finance.spec.ts` |
| **TC-FIN-005** | N3 (Integr) | Apertura de turno con política `SUPERVISOR_ONLY` | ✅ Automatizado | `CashShiftServiceTest.java` |
| **TC-FIN-006** | N3 (Integr) | Techo máximo de gastos de caja menor (`100.00` Bs.) | ✅ Automatizado | `CashShiftServiceTest.java` |
| **TC-FIN-007** | N3 (Integr) | Control dual en autoaprobación de gastos | ✅ Automatizado | `CashShiftServiceTest.java` |
| **TC-FIN-008..012** | N4 (E2E) | `/cash-control` vivo, filtros comandas, aprobación, arqueo y `/finance` | ✅ Automatizado | `frontend/e2e/shift-lifecycle.spec.ts` |
| **TC-FIN-013** | N2 / N3 | Histórico multicriterio, drill-down `<app-shift-detail-modal>` y CSV (`TASK-508`) | ✅ Automatizado | `CashShiftServiceTest.java`, `finance.service.spec.ts`, `finance.component.spec.ts`, `shift-detail-modal.component.spec.ts`, `csv-exporter.spec.ts` |
| **TC-FIN-014** | N3 (Integr) | Historial de arqueos con filtros nulos vía JPA Specification (`TASK-626`) | ✅ Automatizado | `CashShiftServiceTest.java` |
| **TC-E2E-S5** | N4 (E2E) | Master Business Journey Sprint 5 (Parámetros, SKU, PIN, Delivery, Anulación, CSV) | ✅ Automatizado | `frontend/e2e/sprint5-journey.spec.ts` |

### 2.5 ERP — Inventario y Kardex Polimórfico

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-INV-001..004** | N4 (E2E) | KPIs insumos, existencias, Kardex y ajuste físico | ✅ Automatizado | `frontend/e2e/inventory.spec.ts` |
| **TC-INV-005** | N1 / N3 | Deducción polimórfica (`RECIPE_BOM_STRICT`, `DISH_AS_INVENTORY_UNIT`, `COMMERCIAL_NO_INVENTORY`) y listener `OrderPaidEvent` | ✅ Automatizado | `InventoryStrategyFactoryTest.java`, `InventoryEventListenerTest.java`, `DailyMenuAndServiceSessionIntegrationTests.java` |
| **TC-INV-006** | N2 (Comp) | Cálculo automático de costo unitario desde Valor Total del Lote y separación visual Stock Inicial vs Ajuste (`TASK-635`) | ✅ Automatizado | `inventory.component.spec.ts`, `inventory.service.spec.ts` |

### 2.6 ERP — Configuración, Core HTTP, Inactividad, RBAC y UI Kit

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-CFG-001** | N1 / N3 | Resolución jerárquica de parámetros, caché, ETags HTTP 304 y API `/settings` | ✅ Automatizado | `CascadingParameterResolverTest.java`, `ConfigurationControllerIntegrationTest.java`, `ConfigurationServiceTest.java`, `ParameterCacheServiceTest.java`, `TenantConfigServiceTest.java`, `configuration.service.spec.ts` |
| **TC-CFG-002** | N2 / N3 | Catálogo JSON humanizado, búsqueda multicriterio y ayuda contextual (`TASK-510`) | ✅ Automatizado | `SystemParameterCatalogTest.java`, `parameters.component.spec.ts`, `context-help.component.spec.ts` |
| **TC-RBAC-001** | N2 / N3 | Roles dinámicos, privilegios agrupados, asignación multi-sucursal y directiva UI | ✅ Automatizado | `RbacDynamicRolesIntegrationTests.java`, `roles.component.spec.ts`, `has-privilege.directive.spec.ts` |
| **TC-CORE-001** | N1 / N2 / N3 | Serialización ISO fechas/horas (`ADR-0006`), `GlobalExceptionHandler` RFC 7807, `IdleTimerService` e interceptores HTTP | ✅ Automatizado | `DateTimeSerializationTests.java`, `GlobalExceptionHandlerTest.java`, `error.interceptor.spec.ts`, `idle-timer.service.spec.ts` |
| **TC-UIKIT-001..004** | N2 (Comp) | `ThemeService`, `AppComponent` mini-rail, 8 componentes UI Kit y cola `z-[9999]` de Toasts | ✅ Automatizado | `app.component.spec.ts`, `theme.service.spec.ts`, `ui-kit.spec.ts`, `notification.service.spec.ts` |

### 2.7 Backoffice SaaS (`backoffice-frontend/` & `modules.backoffice`)

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-BO-AUTH-001** | N1 / N3 | `platform_admins`, JWT por audiencia, bootstrap fail-fast y *Break-Glass* | ✅ Automatizado | `PlatformJwtServiceTest.java`, `PlatformAuthAndBootstrapIntegrationTests.java` |
| **TC-BO-SAAS-001** | N1 / N3 | RBAC plataforma, pagos FIFO/crédito, gracia, bloqueos, cuotas y telemetría | ✅ Automatizado | `SubscriptionPlanAndLedgerServiceTest.java`, `BackofficeSaaSIntegrationTests.java` |
| **TC-BO-FE-001** | N2 (Comp) | Auth `mustChangePassword`, refresh 401, RBAC, crédito, Storage probe y loggers | ✅ Automatizado | `formatters.test.ts`, `httpClient.test.ts`, `AppRoutes.test.tsx`, `TenantManagement.test.tsx` |
| **TC-BO-OBS-001** | N2 / N3 | Búsqueda multicriterio de auditoría plataforma y detalle JSON (`TASK-616`) | ✅ Automatizado | `PlatformAuditSearchTest.java`, `ObservabilityPage.test.tsx` |
| **TC-BO-TENANT-001** | N2 / N3 | Alta tenant con dirección/email opcionales y estado `Sin primer ingreso` (`TASK-617`, `TASK-618`) | ✅ Automatizado | `BackofficeTenantFirstLoginTest.java`, `TenantsPage.test.tsx` |
| **TC-BO-USERS-001** | N2 / N3 | Listado de usuarios de tenant, reset de contraseña temporal y estado (`TASK-625`) | ✅ Automatizado | `BackofficeTenantUsersTest.java`, `TenantUsersTab.test.tsx` |
| **TC-BO-PLANS-001** | N2 / N3 | Planes categorizados (`PUBLIC_ONBOARDING`/`TRIAL`/`CUSTOM_PRIVATE`) e ilimitados gratis (`TASK-623`) | ✅ Automatizado | `SubscriptionPlanCategoryAndUnlimitedTest.java`, `PlansPage.test.tsx` |
| **TC-BO-ADMINS-001** | N2 / N3 | Email opcional en `platform_admins` y política configurable de contraseñas (`TASK-624`) | ✅ Automatizado | `PlatformAdminOptionalEmailAndPasswordPolicyTest.java`, `AdminsPage.test.tsx` |
| **TC-BO-UI-001** | N2 (Comp) | Primitivas UI reutilizables y Dark Mode persistente en Backoffice (`TASK-620`, `TASK-622`) | ✅ Automatizado | `UiPrimitives.test.tsx`, `ThemeProvider.test.tsx` |

### 2.8 Arquitectura, Migraciones, Storage Agnóstico y DevSecOps

| ID Caso | Nivel | Descripción / Flujo | Estado | Archivo Ejecutable / Referencia |
| :--- | :---: | :--- | :---: | :--- |
| **TC-ARQ-001** | N3 (Arq) | Arranque de contexto Spring Boot, límites Spring Modulith (`verify()`) y migraciones Flyway `V1`–`V24` | ✅ Automatizado | `RestaurantApplicationTests.java`, `RestaurantModularityTests.java`, `FlywayMigrationTest.java` |
| **TC-INFRA-001** | N1 / N3 | Perfiles Twelve-Factor, HikariCP, CORS externalizado y `@Profile` seeders | ✅ Automatizado | `TwelveFactorProfileTests.java` |
| **TC-STORAGE-001** | N1 / N3 | Motor `core.storage` (`LOCAL` + `S3`), *magic bytes* y `platform_settings` | ✅ Automatizado | `MediaStorageServiceTest.java`, `PlatformSettingsServiceImplTest.java`, `CatalogIntegrationTest.java` |
| **TC-INFRA-DEVSECOPS-001** | N3 / Ops | Stack `testing-local`, `env.js`, backup/restore GPG AES-256 y `run-security-scan.sh` | ✅ Automatizado | `api-base-url.interceptor.spec.ts`, `docker-compose.testing-local.yml`, `run-security-scan.sh` |

---

## 3. Catálogo Exhaustivo de Suites Automatizadas en el Repositorio (`release/sprint-6`)

### 3.1 Backend Java / Spring Boot (`49` clases Surefire / `213` `@Test`)

*(Adicionalmente existe `TestH2DbConfig.java` como `@TestConfiguration` auxiliar de soporte H2, completando los `50` archivos Java en `backend/src/test/`).*

| # | Paquete / Ruta relativa en `backend/src/test/java/com/restaurant/app/` | Tests (`@Test`) |
| :---: | :--- | :---: |
| 1 | `FlywayMigrationTest.java` | 3 |
| 2 | `RestaurantApplicationTests.java` | 1 |
| 3 | `RestaurantModularityTests.java` | 2 |
| 4 | `core/common/DateTimeSerializationTests.java` | 1 |
| 5 | `core/common/GlobalExceptionHandlerTest.java` | 9 |
| 6 | `core/config/PlatformSettingsServiceImplTest.java` | 2 |
| 7 | `core/config/TenantConfigServiceTest.java` | 3 |
| 8 | `core/config/TwelveFactorProfileTests.java` | 5 |
| 9 | `core/security/AuthIntegrationTests.java` | 13 |
| 10 | `core/security/JwtServiceTest.java` | 4 |
| 11 | `core/security/RbacDynamicRolesIntegrationTests.java` | 5 |
| 12 | `core/security/SessionLifecycleIntegrationTests.java` | 3 |
| 13 | `core/security/UserIntegrationTests.java` | 10 |
| 14 | `core/security/internal/UserManagementAdminResetTest.java` | 2 |
| 15 | `core/storage/internal/MediaStorageServiceTest.java` | 4 |
| 16 | `modules/backoffice/internal/BackofficeSaaSIntegrationTests.java` | 2 |
| 17 | `modules/backoffice/internal/BackofficeTenantFirstLoginTest.java` | 2 |
| 18 | `modules/backoffice/internal/BackofficeTenantUsersTest.java` | 3 |
| 19 | `modules/backoffice/internal/PlatformAdminOptionalEmailAndPasswordPolicyTest.java` | 3 |
| 20 | `modules/backoffice/internal/PlatformAuditSearchTest.java` | 1 |
| 21 | `modules/backoffice/internal/PlatformAuthAndBootstrapIntegrationTests.java` | 3 |
| 22 | `modules/backoffice/internal/PlatformJwtServiceTest.java` | 2 |
| 23 | `modules/backoffice/internal/SubscriptionPlanAndLedgerServiceTest.java` | 7 |
| 24 | `modules/backoffice/internal/SubscriptionPlanCategoryAndUnlimitedTest.java` | 2 |
| 25 | `modules/catalog/ComboIntegrationTests.java` | 3 |
| 26 | `modules/catalog/DailyMenuAndServiceSessionIntegrationTests.java` | 3 |
| 27 | `modules/catalog/ModifierIntegrationTests.java` | 3 |
| 28 | `modules/catalog/internal/CatalogDataInitializerTest.java` | 1 |
| 29 | `modules/catalog/internal/CatalogIntegrationTest.java` | 13 |
| 30 | `modules/catalog/internal/CatalogPublicApiTest.java` | 7 |
| 31 | `modules/catalog/internal/DailyMenuServiceTest.java` | 1 |
| 32 | `modules/catalog/internal/QuotaAdjustmentTest.java` | 1 |
| 33 | `modules/catalog/internal/ShiftMenuInstantiationTest.java` | 1 |
| 34 | `modules/company/CompanyIntegrationTests.java` | 6 |
| 35 | `modules/company/OnboardingIntegrationTests.java` | 5 |
| 36 | `modules/configuration/internal/CascadingParameterResolverTest.java` | 4 |
| 37 | `modules/configuration/internal/ConfigurationControllerIntegrationTest.java` | 5 |
| 38 | `modules/configuration/internal/ConfigurationServiceTest.java` | 6 |
| 39 | `modules/configuration/internal/ParameterCacheServiceTest.java` | 4 |
| 40 | `modules/configuration/internal/SystemParameterCatalogTest.java` | 7 |
| 41 | `modules/finance/internal/CashShiftServiceTest.java` | 11 |
| 42 | `modules/inventory/internal/InventoryEventListenerTest.java` | 3 |
| 43 | `modules/inventory/internal/InventoryStrategyFactoryTest.java` | 1 |
| 44 | `modules/inventory/internal/KardexServiceTest.java` | 7 |
| 45 | `modules/pos/AtomicQuotaEnforcementTest.java` | 1 |
| 46 | `modules/pos/OrderCancellationIntegrationTests.java` | 5 |
| 47 | `modules/pos/PromotionIntegrationTests.java` | 4 |
| 48 | `modules/pos/internal/PosIntegrationTest.java` | 7 |
| 49 | `modules/pos/internal/PosServiceTest.java` | 12 |
| | **Total Backend (`./mvnw clean test`)** | **213** |

---

### 3.2 ERP Frontend Angular 22 (`43` archivos `.spec.ts` / `390` tests)

| # | Archivo relativo en `frontend/src/app/` | Casos (`it`/`test`) |
| :---: | :--- | :---: |
| 1 | `app.component.spec.ts` | 14 |
| 2 | `core/components/product-tour/product-tour.component.spec.ts` | 3 |
| 3 | `core/directives/has-privilege.directive.spec.ts` | 3 |
| 4 | `core/guards/auth.guard.spec.ts` | 11 |
| 5 | `core/interceptors/api-base-url.interceptor.spec.ts` | 4 |
| 6 | `core/interceptors/auth.interceptor.spec.ts` | 4 |
| 7 | `core/interceptors/error.interceptor.spec.ts` | 6 |
| 8 | `core/repositories/repositories.spec.ts` | 7 |
| 9 | `core/services/auth.service.spec.ts` | 7 |
| 10 | `core/services/branch-context.service.spec.ts` | 6 |
| 11 | `core/services/catalog.service.spec.ts` | 18 |
| 12 | `core/services/company.service.spec.ts` | 5 |
| 13 | `core/services/configuration.service.spec.ts` | 6 |
| 14 | `core/services/finance.service.spec.ts` | 5 |
| 15 | `core/services/idle-timer.service.spec.ts` | 4 |
| 16 | `core/services/inventory.service.spec.ts` | 5 |
| 17 | `core/services/notification.service.spec.ts` | 3 |
| 18 | `core/services/onboarding-tour.service.spec.ts` | 7 |
| 19 | `core/services/onboarding.service.spec.ts` | 3 |
| 20 | `core/services/pos.service.spec.ts` | 26 |
| 21 | `core/services/theme.service.spec.ts` | 6 |
| 22 | `core/services/user.service.spec.ts` | 6 |
| 23 | `features/auth/login/login.component.spec.ts` | 14 |
| 24 | `features/cash-control/cash-control.component.spec.ts` | 13 |
| 25 | `features/catalog/catalog.component.spec.ts` | 29 |
| 26 | `features/catalog/menus/daily-menus.component.spec.ts` | 6 |
| 27 | `features/company/company.component.spec.ts` | 6 |
| 28 | `features/finance/components/shift-detail-modal/shift-detail-modal.component.spec.ts` | 6 |
| 29 | `features/finance/finance.component.spec.ts` | 14 |
| 30 | `features/inventory/inventory.component.spec.ts` | 11 |
| 31 | `features/onboarding/onboarding.component.spec.ts` | 7 |
| 32 | `features/pos/pos.component.spec.ts` | 58 |
| 33 | `features/profile/profile.component.spec.ts` | 6 |
| 34 | `features/settings/parameters/parameters.component.spec.ts` | 13 |
| 35 | `features/users/roles/roles.component.spec.ts` | 4 |
| 36 | `features/users/users.component.spec.ts` | 6 |
| 37 | `shared/components/bottom-sheet/bottom-sheet.component.spec.ts` | 5 |
| 38 | `shared/components/ui/authorization-queue/authorization-queue.component.spec.ts` | 7 |
| 39 | `shared/components/ui/context-help/context-help.component.spec.ts` | 5 |
| 40 | `shared/components/ui/emoji-picker/emoji-picker.component.spec.ts` | 7 |
| 41 | `shared/components/ui/image-cropper-modal/image-cropper-modal.component.spec.ts` | 7 |
| 41b | `shared/components/ui/camera-capture-modal/camera-capture-modal.component.spec.ts` | 3 |
| 42 | `shared/components/ui/ui-kit.spec.ts` | 6 |
| 43 | `shared/utils/csv-exporter.spec.ts` | 2 |
| | **Total ERP Frontend (`npm test -- --watch=false`)** | **390** |

---

### 3.3 Backoffice Frontend React 19 (`11` archivos `.test.*` / `22` tests)

| # | Archivo relativo en `backoffice-frontend/src/` | Tests |
| :---: | :--- | :---: |
| 1 | `AppRoutes.test.tsx` | 3 |
| 2 | `components/UiPrimitives.test.tsx` | 2 |
| 3 | `components/tenant/TenantManagement.test.tsx` | 3 |
| 4 | `components/tenant/TenantUsersTab.test.tsx` | 2 |
| 5 | `context/ThemeProvider.test.tsx` | 1 |
| 6 | `pages/AdminsPage.test.tsx` | 1 |
| 7 | `pages/ObservabilityPage.test.tsx` | 2 |
| 8 | `pages/PlansPage.test.tsx` | 1 |
| 9 | `pages/TenantsPage.test.tsx` | 2 |
| 10 | `services/httpClient.test.ts` | 2 |
| 11 | `utils/formatters.test.ts` | 3 |
| | **Total Backoffice React (`npm test`)** | **22** |

---

### 3.4 Playwright E2E (`9` archivos `.spec.ts` / `41` tests + `5` Page Objects)

| # | Archivo en `frontend/e2e/` | Tests |
| :---: | :--- | :---: |
| 1 | `auth.spec.ts` | 4 |
| 2 | `catalog.spec.ts` | 3 |
| 3 | `finance.spec.ts` | 4 |
| 4 | `inventory.spec.ts` | 4 |
| 5 | `pos.spec.ts` | 5 |
| 6 | `shift-lifecycle.spec.ts` | 6 |
| 7 | `sprint5-journey.spec.ts` | 8 |
| 8 | `sprint7-8-operations.spec.ts` | 5 |
| 9 | `sprint8-multivertical.spec.ts` | 2 |
| | **Total Playwright E2E** *(Page Objects: `auth.page.ts`, `pos.page.ts`, `cash-control.page.ts`, `finance.page.ts`, `sprint8.page.ts`)* | **41** |

---

## 4. Pruebas Manuales UAT Validadas & Backlog de Automatización E2E

| ID Caso | Aplicación / Módulo | Flujo Validado / Por Automatizar | Estado | Referencia |
| :--- | :--- | :--- | :---: | :--- |
| **TC-UAT-001** | Backoffice | Bootstrap limpio + Config inicial Backoffice + Alta Plan + Aprovisionamiento Inquilino | ✅ UAT Validada $\rightarrow$ E2E | [`casos_uat_y_regresion.md#tc-uat-001`](./casos_uat_y_regresion.md#tc-uat-001) |
| **TC-UAT-002** | ERP Onboarding + Backoffice | Alta de primer restaurante desde cero + verificación suscripción/telemetría en Backoffice | ✅ UAT Validada $\rightarrow$ E2E | [`casos_uat_y_regresion.md#tc-uat-002`](./casos_uat_y_regresion.md#tc-uat-002) |
| **TC-UAT-003** | Backoffice + ERP Auth/Users | `mustChangePassword` obligatorio post-reset y políticas de email en `/users` (`TASK-628` + `82ecd5e`) | ✅ UAT Validada $\rightarrow$ E2E | [`casos_uat_y_regresion.md#tc-uat-003`](./casos_uat_y_regresion.md#tc-uat-003) |
| **TC-UAT-004** | ERP Catálogo / POS / Caddy | Subida y visualización WebP `/uploads/dishes/...` en `http://app.localhost` (`TASK-629`) | ✅ UAT Validada $\rightarrow$ E2E | [`casos_uat_y_regresion.md#tc-uat-004`](./casos_uat_y_regresion.md#tc-uat-004) |
| **TC-UAT-005** | ERP Catálogo / POS / Caja | Edición platos/categorías, precios sucursal, clonado destino y limpieza jerga (`TASK-630`–`632`) | ✅ UAT Validada $\rightarrow$ E2E | [`casos_uat_y_regresion.md#tc-uat-005`](./casos_uat_y_regresion.md#tc-uat-005) |
| **TC-UAT-006** | ERP Catálogo / Menús / POS | Jornada compartida, menús multi-día (`V24`), combos `MENU_COURSE`, cupos ilimitados y cambio en ticket (`TASK-634` + `82ecd5e`) | ✅ UAT Validada $\rightarrow$ E2E | [`casos_uat_y_regresion.md#tc-uat-006`](./casos_uat_y_regresion.md#tc-uat-006) |
| **TC-UAT-007** | ERP Insumos / Inventario | CRUD seguro de insumos, Stock Inicial vs Ajuste y costo por Valor Total del Lote (`TASK-635`) | ✅ UAT Validada $\rightarrow$ E2E | [`casos_uat_y_regresion.md#tc-uat-007`](./casos_uat_y_regresion.md#tc-uat-007) |
| **TC-UAT-008** | ERP POS / Finanzas | Devolución remota con inferencia automática de monto de orden original (`TASK-701`) | ✅ Automatizado | `cash-control.component.spec.ts` |
| **TC-UAT-009** | ERP Auth / UX | Acceso transparente `/t/:slug`, persistencia en navegador y cambio discreto de empresa (`TASK-707`) | ✅ Automatizado | `login.component.spec.ts`, `onboarding.component.spec.ts` |
| **TC-UAT-010** | ERP Catálogo / Menús | Combos dinámicos por categorías reales, SKU auto-inferido y menús por día (`TASK-708`–`TASK-710`) | ✅ Automatizado | `catalog.component.spec.ts`, `daily-menus.component.spec.ts` |
| **TC-UAT-011** | ERP Inventario / Compras | Desacoplamiento SPI `InventoryBridgePort`, auto-sincronización insumos y carga en lote de compras (`TASK-712`–`TASK-713`) | ✅ Automatizado | `inventory.component.spec.ts`, `RestaurantModularityTests.java` |
| **TC-UAT-012** | ERP POS / Catálogo | Precios condicionales (autoApply vs banner [Aplicar]/[Omitir]), descuentos granulares y precio libre supervisado (`TASK-714`–`TASK-715`) | ✅ Automatizado | `PricingRuleServiceTest.java`, `pos.component.spec.ts`, `pos.service.spec.ts` |
| **TC-UAT-013** | ERP Reporting / Finanzas | Motor agnóstico de comprobantes en HTML (`ROLL_58MM`/`ROLL_80MM`/`LETTER`), impresión por iframe y vista detalle finanzas (`TASK-716`–`TASK-717`) | ✅ Automatizado | `ReportingServiceTest.java`, `report-print.service.spec.ts`, `finance.component.spec.ts` |
| **TC-FUT-001** | ERP POS | Delivery & Llevar (cubierto en `TC-POS-012` y `TC-E2E-S5`; cableado de parámetros completado en `TASK-711`) | ✅ Automatizado | `frontend/e2e/sprint5-journey.spec.ts` |
| **TC-FUT-002** | ERP Fiscal | Facturación Electrónica (NIT/CI y código QR fiscal, `PB-007`) | ⏳ Futuro | Product Backlog P2 |
| **TC-FUT-003** | ERP Inventario | Mermas directas, pre-elaborados y compras (`TASK-636` / `PB-021`) | 🔄 Parcial en Backend | `OrderCancellationIntegrationTests.java` |
| **TC-FUT-004** | ERP Inventario | Transferencias de insumos entre sucursales (`PB-004`) | ⏳ Futuro | Product Backlog P1 |
| **TC-FUT-005** | ERP Finanzas | Arqueo Ciego (*Blind Count*) — cubierto en `TC-FIN-013` / `TC-E2E-S5` | 🔄 Parcial en E2E | `frontend/e2e/sprint5-journey.spec.ts` |

---

## 5. Pruebas Agregadas y Certificadas en Sprint 8 (`TASK-801`–`TASK-814`)

| ID Caso | Nivel | Descripción / Cobertura Verificada | Casos / Archivo Ejecutable |
| :--- | :---: | :--- | :--- |
| **TC-S8-001** | N3 (Arq) | Regla ArchUnit `inventoryShouldNotDependOnCatalogDirectly()` + `ConsumptionResolverPort` (`TASK-801`) | `RestaurantModularityTests.java` (`4` `@Test`) |
| **TC-S8-002** | N3 (Integr) | Verticales públicas (`/api/v1/public/verticals`), rechazo `COMING_SOON` (`GYM`), onboarding ligero con `DailyMenu` demo (`V30`), progreso Guía Inicial (`V31`), aislamiento multi-tenant y rechazo anti-XSS en step keys | `OnboardingIntegrationTests.java` (`7` `@Test`) |
| **TC-S8-003** | N1 / N2 | Políticas multi-rubro de cancelación y stock (`KITCHEN_PREP_CHECK`, `RESTOCK_OR_DAMAGE`, `NO_PHYSICAL_IMPACT`) en Kardex y CashControl (`TASK-802`) | `KardexServiceTest.java` (`8` `@Test`), `cash-control.component.spec.ts` |
| **TC-S8-004** | N1 / Sec | Validación anti-SSRF en impresión TCP (`169.254.169.254`, `8.8.8.8`, puerto `22`), parámetro `reporting.tcp_printing_enabled` y catálogo de 24 parámetros (`TASK-803`) | `TcpPrinterClientServiceTest.java` (`3` `@Test`), `SystemParameterCatalogTest.java` (`8` `@Test`), `esc-pos-encoder.service.spec.ts` (`1` test) |
| **TC-S8-005** | N2 (Comp) | Rediseño Split-Screen `AuthShell`, enrutamiento inteligente `/`, Onboarding 3 pasos inline, Login unificado y Sidebar declarativo de 2 niveles (`TASK-807` / `TASK-801` / `TASK-808`) | `auth.guard.spec.ts`, `onboarding.component.spec.ts`, `login.component.spec.ts`, `app.component.spec.ts` |
| **TC-S8-006** | N2 (Comp) | Spotlight `driver.js` (`GuidedSpotlightService`), Tour Guiado push-viewport `100vh` con Paso 0 (`/t/:slug`) y Hitos 1–5 (`TASK-804` / `TASK-810`) | `guided-spotlight.service.spec.ts`, `onboarding-tour.service.spec.ts`, `product-tour.component.spec.ts` |
| **TC-S8-007** | N2 / Sec | Parser AST `parseWikiMarkdown()` libre de XSS (`<script>`/`<img onerror>`), Wiki ERP `/help/wiki` por RBAC/vertical y Wiki Backoffice `/platform/wiki` (`TASK-805`) | `wiki-markdown.parser.spec.ts`, `wiki.component.spec.ts`, `WikiPage.test.tsx` (`2` tests) |
| **TC-S8-008** | N4 (E2E) | Bloque A (`E2E-S8-01`..`08`): Split-Screen Onboarding Claro/Oscuro, Login `/t/:slug`, Sidebar 2 niveles + Mini-Rail flyout, Guía Inicial `V31` + Spotlight Dark (`driver.js`), Wiki ERP (`/help/wiki`), Impresión ESC/POS (`/settings/reporting` con `<iframe sandbox>`), Cancelación Multi-Rubro y Backoffice Verticales + Wiki (`/tenants`, `/platform/wiki`) — **certificado live PostgreSQL 16 (`V1`–`V32`) + Chromium** | `frontend/e2e/sprint8-multivertical.spec.ts` (`2` tests), `frontend/e2e/sprint7-8-operations.spec.ts` (Tests `1`, `2`, `4`, `5`, `6`) + `frontend/e2e/pages/sprint8.page.ts` |
| **TC-S8-009** | N4 (E2E) | Bloque B (`E2E-S7-01`..`03`): Inventario Desacoplado (`/inventory?tab=batch-load`), Carga Múltiple en Lote (`<app-searchable-select>`) + Bitácora + Kardex, Precio Libre y Descuento por Orden en POS, y Drill-Down Finanzas (`/finance` Resumen vs Modal Detalle) — **certificado live PostgreSQL 16 (`V1`–`V32`) + Chromium** | `frontend/e2e/sprint7-8-operations.spec.ts` (Tests `3`, `4`) |
| **TC-S8-010** | N2 (Comp) | Onboarding inline sin modales flotantes y Creador de Combos 2 columnas (`lg:grid-cols-12`) con auto-cálculo inteligente de Precio Base (`TASK-808`) | `onboarding.component.spec.ts`, `catalog.component.spec.ts` (`39` tests) |
| **TC-S8-011** | N2 (Comp) | Componente `<app-searchable-select>` reutilizable con filtrado por SKU/código y nombre e integración en Inventario y Catálogo (`TASK-809`) | `searchable-select.component.spec.ts`, `inventory.component.spec.ts` (`17` tests), `daily-menus.component.spec.ts` |
| **TC-S8-012** | N2 (Comp) | Retiro de `[•••]` en POS, migración de Reglas de Precios a Catálogo (`?tab=rules`), nombre de empresa en header sidebar y footer global con soporte plataforma (`TASK-813`) | `pricing-rules-panel.component.spec.ts` (`3` tests), `pos.component.spec.ts` (`71` tests), `app.component.spec.ts` (`16` tests) |
| **TC-S8-013** | N3 (Integr) | Migración `V32` (categoría `General` garantizada incluso en `EMPTY`, bloqueo de última categoría), días predeterminados multi-día con `replaceDefaultDayConflicts`, N-menús compatibles (`"Menú incompatible"`), `overridePrice` en `OrderServiceImpl` y ciclo Jornadas (`/api/v1/finance/service-sessions/open` & `/close`) (`TASK-811`, `TASK-812`) | `FlywayMigrationTest.java`, `DailyMenuAndServiceSessionIntegrationTests.java` (`6` `@Test`), `finance.component.spec.ts` (`19` tests) |
| **TC-S8-014** | N4 (E2E) | Test 6 live (`S8-TASK808..813`): Header empresa + `Gestión del Restaurante` + Footer global + ausencia `[•••]` en POS, Tour `100vh` flex-push sin solapar `<main>`, Catálogo (`?tab=rules`, Combos 2-col, Menús con 7 chips + buscador) y Finanzas `?tab=sessions` Modal Abrir Jornada — **certificado live PostgreSQL 16 (`V1`–`V32`) + Chromium (`8/8` PASS)** | `frontend/e2e/sprint7-8-operations.spec.ts` (Test `6`) |
| **TC-S8-015** | N1 / N3 / Sec | Hardening HTTP 3 capas (`TASK-814`): manejo RFC 7807 `404` (`NoResourceFoundException`) y `405` (`HttpRequestMethodNotSupportedException`) sin stacktraces ni fuga de rutas internas, bloqueo anti-`.env` / path traversal, whitelist estricta en `/uploads/dishes/**` y restricción `GET`/`HEAD` únicamente — **certificado en verde (`276` backend tests, `0` bugs SpotBugs, `failures=0` DevSecOps)** | `GlobalExceptionHandlerTest.java` (`11` `@Test`), `HttpHardeningIntegrationTest.java` (`6` `@Test`) |

---

## 6. Pruebas Agregadas y Certificadas en Sprint 9 — Track 9A (`TASK-901`–`TASK-905`)

| ID Caso | Nivel | Descripción / Cobertura Verificada | Casos / Archivo Ejecutable |
| :--- | :---: | :--- | :--- |
| **TC-S9A-001** | N1 / Sec | Hardening `@Version` (`OptimisticLockingFailureException` / `ObjectOptimisticLockingFailureException` / `OptimisticLockException` -> HTTP `409 Conflict` / `CONCURRENT_MODIFICATION`), resolución de IP confiable `ClientIpResolver` (`server.forward-headers-strategy: framework`) y headers Nginx/Caddy preservando cámara/USB (`TASK-901`) | `GlobalExceptionHandlerTest.java` (`13` `@Test`), `ClientIpResolverTest.java` (`2` `@Test`) |
| **TC-S9A-002** | N1 / N3 | Caché selectivo **Caffeine** (`CacheConfig` / `CacheEvictionSupport`), hit/evict `AFTER_COMMIT` con aislamiento multi-tenant estricto sin `allEntries = true`, `BranchOwnershipCacheService`, `RolePermissionService`, catálogo base e inmutabilidad de stock/cupos/caja (`TASK-902`, [ADR-0034](../adr/0034_selective_caffeine_cache_and_invalidation.md)) | `SelectiveCaffeineCacheIntegrationTest.java` (`3` `@Test`), `ParameterCacheServiceTest.java`, `TenantConfigServiceTest.java`, `PlatformSettingsServiceImplTest.java`, `CatalogIntegrationTest.java` |
| **TC-S9A-003** | N2 / N3 / Sec | Sesión híbrida `HttpOnly` cookie + Access Token en RAM (`RefreshTokenCookieHelper`), rotación en cookies y header `X-Requested-With`; Backoffice RAM puro + bootstrap silent refresh (`tokenStorage.ts`, `httpClient.ts`); ERP Angular con `0` JWT en `localStorage`, recarga `F5` POS offline (`status === 0`, Dexie) y exención Kiosko `GYM` (`KIOSK_EXEMPT_PERMISSION = 'access:checkin_kiosk'`, `setKioskExemption`, keep-alive) (`TASK-903`, [ADR-0035](../adr/0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md)) | `HttpOnlyCookieSessionIntegrationTests.java` (`1` `@Test`), `SessionLifecycleIntegrationTests.java`, `backoffice-frontend/src/services/httpClient.test.ts` (`4` tests), `AppRoutes.test.tsx` (`3` tests), `frontend/src/app/core/services/auth.service.spec.ts` (`8` tests), `auth.interceptor.spec.ts` (`5` tests), `idle-timer.service.spec.ts` (`8` tests) |
| **TC-S9A-004** | N1 / N2 / N3 / Sec | Rate limiting adaptativo nativo Caffeine (`RateLimiterPort`, `CaffeineRateLimiterAdapter`, `AuthRateLimitFilter`), clave compuesta `(IP + login/tenant)` + umbral por IP, HTTP `429` + `Retry-After`, semilla `V33` (`6` claves `security.rate_limit.*` en `platform_settings`) y consola Backoffice en caliente (`TASK-904`, [ADR-0036](../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md)) | `CaffeineRateLimiterAdapterTest.java` (`2` `@Test`), `AuthRateLimitFilterIntegrationTest.java` (`2` `@Test`), `FlywayMigrationTest.java` (`10` `@Test`), `backoffice-frontend/src/pages/PlatformSettingsPage.test.tsx` (`1` test) |
| **TC-S9A-005** | N3 (Arq / Integr) | Módulo `core.audit` asíncrono (`TenantAuditEvent` `@ApplicationModuleListener` + `ImmediateSecurityAuditEvent` `@EventListener @Async` en `REQUIRES_NEW` vía `TenantAuditWriter`), migración `V34` (`tenant_audit_logs` `PARTITION BY RANGE (created_at)` + `ensure_tenant_audit_log_partition`), verificación ArchUnit (`ApplicationModules.verify()`) y análisis estático SpotBugs/FindSecBugs `0` bugs (`TASK-905`, [ADR-0036](../adr/0036_adaptive_rate_limiting_and_partitionable_tenant_audit.md)) | `TenantAuditIntegrationTest.java` (`2` `@Test`), `FlywayMigrationTest.java` (`10` `@Test`), `RestaurantModularityTests.java` (`4` `@Test`) |
| **TC-S9A-006** | N1 / N2 | Bugfix Modal Comprobante POS (`BUG-901`): helpers puros `formatPaperFormatShortLabel` y `formatCompactReceiptTemplateLabel` (`58mm` / `80mm` / `Carta` con desambiguación corta), prevención de desborde horizontal en `<select data-testid="pos-select-receipt-template">`, visibilidad garantizada de `Nueva Venta` (`close-ticket-btn`) y cierre explícito por `close-ticket-x-btn` (`×`), backdrop `aria-hidden` y tecla `Escape` | `frontend/src/app/core/reporting/reporting.models.spec.ts` (`3` tests), `frontend/src/app/features/pos/pos.component.spec.ts` (`73` tests) |

---

## 7. Pruebas Agregadas y Certificadas en Sprint 9 — Track 9B (`TASK-906A`–`TASK-911`)

| ID Caso | Nivel | Descripción / Cobertura Verificada | Casos / Archivo Ejecutable |
| :--- | :---: | :--- | :--- |
| **TC-S9B-001** | N2 (UI/Shell) | Design System v3.1 (`4` temas `60-30-10`, selector `🎨`, Topbar transparente, Mini-Rail `shortLabel`, `<app-drawer>` relativo con `isDirty` guard, `RightSidebarService` excluyente y SVG offline) (`TASK-906A`) | `theme.service.spec.ts`, `ui-kit.spec.ts`, `right-sidebar.service.spec.ts`, `app.component.spec.ts` |
| **TC-S9B-002** | N2 / N3 | Catálogo `SERVICE` bloqueado en `COMMERCIAL_NO_INVENTORY`, POS `customerId` lógico en `OrderPaidEvent`/`OrderCancelledEvent`, visibilidad configurable de modalidades `pos.order_mode_visibility` (`V35`) y panel 3-vistas POS (`TASK-907`) | `AgnosticPosAndCatalogIntegrationTest.java` (`3` `@Test`), `SystemParameterCatalogTest.java`, `catalog.component.spec.ts`, `pos.component.spec.ts` (`75` tests) |
| **TC-S9B-003** | N3 / Sec | Módulo `modules.customers` (`V36`), `customer_fitness_profiles` 1:1, `CustomerCreatedEvent`, unicornio CI por tenant y almacenamiento endurecido `/uploads/customers/**` (`TASK-908`) | `CustomerIntegrationTest.java`, `HttpHardeningIntegrationTest.java`, `FlywayMigrationTest.java` (`13` `@Test`) |
| **TC-S9B-004** | N1 / N3 | Motor puro `SubscriptionStateEngine` & `CheckInPolicyEngine` + módulo `modules.subscriptions` (`V37`), triggers `N:M`, multi-plan, freeze/unfreeze, anulación POS, SSE `live-stream` y sync offline (`TASK-909`, `TASK-910`) | `SubscriptionDomainEngineTest.java` (`4` `@Test`), `SubscriptionsAndAccessIntegrationTest.java`, `RestaurantModularityTests.java` (`4` `@Test`) |
| **TC-S9B-005** | N1 / N2 | Dexie `version(5)` (`cachedCustomers`, `pendingAttendanceLogs`), SSE `fetch` streaming con header `Bearer`, contingencia `OFFLINE_OPTIMISTIC` ante HTTP 503 y 4 vistas Gym (`Members`, `Plans`, `Reception`, `Kiosk` + `kiosk-logout-btn`) (`TASK-908`–`TASK-910`) | `repositories.spec.ts`, `gym-repositories.spec.ts`, `live-attendance-sse.service.spec.ts`, `access-control.service.spec.ts`, `gym-views.spec.ts` |
| **TC-S9B-006** | N2 / N3 / Sec | Activación vertical `GYM`, capabilities dinámicas, onboarding `GYM_STANDARD` sin ciclos Modulith (`CatalogServiceImpl` + `SubscriptionPlanServiceImpl`), parser `figure` Wiki In-App allowlisting `/assets/wiki-diagrams/*.svg` y verificación geométrica `/diagram-design` (`TASK-911`) | `OnboardingIntegrationTests.java` (`7` `@Test`), `wiki-markdown.parser.spec.ts`, `TenantsPage.test.tsx`, `self_check.py --offline`, `verify_geometry.py` |
| **TC-S9B-007** | N4 (E2E POM) | Flujo E2E Vertical `GYM`: onboarding `GYM_STANDARD`, alta de socio con QR y tarjeta `PB-097`, check-in en Recepción y Kiosco fullscreen con logout (descubierto en `npx playwright test --list`) (`TASK-911`) | `frontend/e2e/pages/gym.page.ts`, `frontend/e2e/sprint9b-gym.spec.ts` |
| **TC-S9B-008** | N2 / N3 / Arq | Gestión dinámica de rubros y menús de 2 niveles (`V38`, `BackofficeVerticalController`, `VerticalsPage.tsx` en Backoffice, `NavigationRegistryService` en ERP y verificación ArchUnit/SpotBugs) (`TASK-912`) | `BackofficeVerticalIntegrationTest.java` (`4` `@Test`), `navigation-registry.service.spec.ts` (`3` tests), `VerticalsPage.test.tsx` (`4` tests) |
| **TC-S9B-009** | N2 / Sec / UX | Keep-alive proactivo por actividad + modal de advertencia por inactividad en Backoffice, cookie `HttpOnly` same-origin y buscadores en `PlatformSettingsPage`/`VerticalsPage` (`TASK-913`) | `AuthProvider.test.tsx` (`2` tests), `PlatformSettingsPage.test.tsx` (`2` tests), `VerticalsPage.test.tsx` (`4` tests), `httpClient.test.ts` (`4` tests) |
| **TC-S9B-010** | N2 / N3 / Sec / Arq | Catálogo maestro de programas (`V39`), overrides `GRANT`/`REVOKE` y menú Copy-on-Write por tenant, selector visual SVG Nivel 1, filtro de recursos en roles (`TenantEffectivePermissionsPort`), rutas `/customers` + `/subscriptions/*`, desacople CRM en `MembersComponent`, pestañas sincronizadas con N2 (`/catalog`, `/inventory`), unicidad de `"Catálogo Completo"` y concurrencia sin aborto de transacción PostgreSQL (`TASK-914`, `BUG-902`) | `BackofficeVerticalIntegrationTest.java` (`4` `@Test`), `DynamicComboCategoryAndFullMenuIntegrationTests.java` (`5` `@Test`), `TenantProgramsMenuTab.test.tsx` (`2` tests), `VerticalsPage.test.tsx` (`4` tests), `navigation-registry.service.spec.ts` (`3` tests), `gym-views.spec.ts` (`5` tests) |
| **TC-S9B-011** | N2 (UI / Shell / UX) | Topbar 100% transparente con controles flotantes independientes + píldora `topbar-shift-pill`; retiro de barra superior POS y preservación de banner Caja Cerrada + footer visible en desktop; Drawer push-container relativo `pageDrawer` en Socios/Planes; mini-detalle `checkout-mini-items-summary` en Cobrar Pedido POS; eliminación de terminología `"Comanda"`/`"Plato"` en POS/Caja/Finanzas; selector compacto de plantilla en `cash-control`; y Kiosco en nueva pestaña con icono `external-link` (Suite ERP verificada: `62` archivos / `533` tests pasando) (`TASK-914B`, `TASK-918`) | `app.component.spec.ts`, `navigation-registry.service.spec.ts`, `pos.component.spec.ts` (`76` tests), `cash-control.component.spec.ts` |
| **TC-S9B-012** | N2 / N3 / Arq / Sec | Reconceptualización Multi-Rubro (`TASK-915`): puentes SPI bidireccionales (`InventoryBridgePort` + `CatalogBridgePort` / `CatalogBridgeAdapter`), alta 1-clic de vendible directo hacia Inventario, creación bidireccional opcional desde Inventario y por fila en `batch-load` (`INVENTORY_ONLY` \| `DIRECT_SELLABLE` \| `RAW_MATERIAL`), stock en vivo en Materias Primas, tipado no redundante de Vendibles, rechazo de estrategia física en `SERVICE`, filtro universal `SellableFilterComponent`, ayuda `¿Qué es esto?` + vínculo Kardex directo (`INV:`) en Complementos, verificación ArchUnit `RestaurantModularityTests` y SpotBugs `0` bugs (Backend `312` `@Test`, Frontend `63` archivos / `538` tests) | `AgnosticPosAndCatalogIntegrationTest.java` (`5` `@Test`), `RestaurantModularityTests.java`, `catalog.component.spec.ts`, `inventory.component.spec.ts`, `sellable-filter.component.spec.ts` |
| **TC-S9B-013** | N2 / N3 / Arq | Listas de Venta declarativas (`TASK-916`, `V40`): migración `V40__sales_lists_acl_and_batch_rules.sql` (`selection_mode` + `daily_menu_rules`), resolución declarativa `INCLUDE`/`EXCLUDE` sin materialización del catálogo completo, reglas por Categoría y Tipado heredando precio/stock en vivo, rechazo de `overridePrice` en modo `EXCLUDE`, instanciación en jornadas y selector UI dinámico (`Menús` en Restaurante / `Listas de Venta` en otros rubros) | `FlywayMigrationTest.java` (`14` `@Test`), `DailyMenuAndServiceSessionIntegrationTests.java` (`7` `@Test`), `daily-menus.component.spec.ts` |
| **TC-S9B-014** | N2 (UI / UX) | Wiki In-App ERP y Backoffice orientada a usuario final (`TASK-917`): reformulación libre de jerga técnica interna (`IndexedDB`, `Dexie`, `OrderPaidEvent`, `overridePrice`, `RFC1918`, `mustChangePassword`, rutas/endpoints internos), conservación de diagramas SVG de Gimnasio y renovación visual Stitch (ERP `63` archivos / `540` tests, Backoffice `17` archivos / `40` tests) | `wiki.component.spec.ts`, `backoffice-frontend/src/pages/WikiPage.test.tsx` (`2` tests) |
| **TC-S9B-015** | N2 / N3 (Audit) | Auditoría agnóstica multi-vertical ERP, Backoffice y seeders base Backend (`TASK-919`, `V41`): erradicación de vestigios de restaurante (`"Plato"`, `"Comanda"`, `"Mesero"`, `"Cocina"`) en UI, seeders base (`SystemPermissions`, `ProgramRegistryService`, `DataInitializer`, `parameters-catalog.json`, `QuotaResource`, `ItemSoldOutException`, `onboarding-tour.service.ts`), unificación `"Carta Completa"` $\rightarrow$ `"Catálogo Completo"`, migración `V41` y siembra condicional de rol `KITCHEN` solo para rubro `RESTAURANT` (`OnboardingServiceImpl` / `UserManagementServiceImpl` / `UsersComponent`) (`Backend 315 @Test / SpotBugs 0`, `ERP 63 archivos / 540 tests`, `Backoffice 17 archivos / 40 tests`) | `FlywayMigrationTest.java` (`15` `@Test`), `OnboardingIntegrationTests.java` (`7` `@Test`), `AtomicQuotaEnforcementTest.java`, `pos.component.spec.ts`, `product-tour.component.spec.ts` |

---

## 8. Pruebas Agregadas y Certificadas en Sprint 10 (`PB-099`, `TASK-1001`+)

| ID Caso | Nivel | Descripción / Cobertura Verificada | Casos / Archivo Ejecutable |
| :--- | :---: | :--- | :--- |
| **TC-S10-001** | N1 / N2 / N3 | Tipo de parámetro `MULTI_ENUM` con validación/normalización CSV (`SystemParameterCatalog` + `ConfigurationServiceImpl`), migración `pos.enabled_order_modes` a `MULTI_ENUM`, parámetros `pos.enabled_payment_methods` (`CASH,QR,CARD,TRANSFER`) y `pos.mixed_payment_enabled` (`true`), más componente UI `<app-multi-select-chips>` con mínimo 1 selección y etiquetas legibles en `ParametersComponent` (`Backend 319 @Test / SpotBugs 0`, `ERP 64 archivos / 549 tests`) | `SystemParameterCatalogTest.java` (`9` `@Test`), `ConfigurationServiceTest.java` (`7` `@Test`), `multi-select-chips.component.spec.ts` (`4` tests), `parameters.component.spec.ts` (`14` tests) |
| **TC-S10-002** | N1 / N2 / N3 | Pago Mixto en POS (`V42` tabla `order_payments` + backfill idempotente, `PaymentSplitResolver` validando `pos.enabled_payment_methods` / `pos.mixed_payment_enabled` y vuelto solo sobre `CASH`, emisión en `OrderDto` & `OrderPaidEvent`), desglose real por método de pago (`CASH`, `QR`, `CARD`, `TRANSFER`) en Cierre de Caja, Cierre de Jornada, detalle de auditoría y tickets térmicos, y soporte offline Dexie (`Backend 330 @Test / SpotBugs 0`, `ERP 64 archivos / 556 tests`) | `PaymentSplitResolverTest.java` (`8` `@Test`), `FlywayMigrationTest.java` (`16` `@Test`), `PosIntegrationTest.java` (`8` `@Test`), `CashShiftServiceTest.java` (`12` `@Test`), `PosServiceTest.java` (`13` `@Test`), `RestaurantModularityTests.java` (`4` `@Test`), `pos.service.spec.ts` (`34` tests), `report-print.service.spec.ts` (`10` tests), `pos.component.spec.ts` (`78` tests), `cash-control.component.spec.ts` (`17` tests), `finance.component.spec.ts` (`20` tests), `shift-sales-detail-view.component.spec.ts` (`5` tests) |
| **TC-S10-003** | N1 / N2 / N3 | Voz parametrizable en Control de Acceso (`gym.access_audio_mode` default `BEEP_AND_SPEECH`, plantillas `{nombre}`/`{plan}`/`{dias}` y `gym.access_reception_audio_enabled` default `false`), servicio `AccessAudioService` (`AudioContext` + `window.speechSynthesis` con fallback automático a pitido) y toggle runtime en `/gym/kiosk` y `/gym/reception` (`Backend 331 @Test / SpotBugs 0`, `ERP 65 archivos / 563 tests`) | `SystemParameterCatalogTest.java` (`10` `@Test`), `access-audio.service.spec.ts` (`5` tests), `gym-views.spec.ts` (`7` tests) |
| **TC-S10-004** | N1 / N2 / Sec | Marcado independiente en `/gym/kiosk` sin robo de foco (`gym.kiosk_input_strategy`: `STANDARD_FOCUS`, `WEB_SERIAL`, `LOCAL_BRIDGE_WS` y validación estricta loopback `ws://127.0.0.1` en `gym.kiosk_bridge_ws_url`), clasificación QR/CI, lectura serial line-buffered, reconexión y teardown WebSocket, integración con indicador en Kiosco y agente local Windows `tools/kiosk-input-bridge` con bandeja `NotifyIcon` (`Backend 332 @Test / SpotBugs 0`, `ERP 66 archivos / 569 tests`) | `SystemParameterCatalogTest.java` (`11` `@Test`), `kiosk-input-strategies.spec.ts` (`5` tests), `gym-views.spec.ts` (`8` tests) |
| **TC-S10-005** | N1 / N2 | Favoritos fijables por cajero en POS (`PosFavoritesService` aislado en `localStorage` por `tenant + branch + user`, límite 12, barra superior `pos-favorites-bar` filtrada por Lista de Ventas activa cuando `isDailyMenuRestricted()` es true, pin/unpin en vistas Galería/Compacto/Lista) y flujo exprés de Pase Diario sin seleccionar cliente (`ERP 67 archivos / 575 tests`) | `pos-favorites.service.spec.ts` (`3` tests), `pos.component.spec.ts` (`81` tests) |
| **TC-S10-007** | N1 / N3 / Arq | Módulo `modules.coaches` (`V43` `coaches` + `coach_commission_entries` + `COACHES_MANAGEMENT` + `REPORTS_CENTER`), cálculo puro de comisiones `PERCENTAGE`/`FIXED_PER_SESSION`/`NONE` con `HALF_UP`, CRUD de coaches, liquidación batch (`PENDING -> PAID`), anulación (`PENDING -> VOIDED`), `CoachPublicApi` y verificación ArchUnit (`Backend 338 @Test / SpotBugs 0`) | `CommissionCalculatorTest.java` (`4` `@Test`), `CoachAndCommissionsIntegrationTest.java` (`1` `@Test`), `FlywayMigrationTest.java` (`17` `@Test`), `RestaurantModularityTests.java` (`4` `@Test`) |
| **TC-S10-008** | N3 / Arq | Módulo `modules.analytics` (`/api/v1/reports/access`, `/api/v1/reports/coach-commissions`, `/api/v1/reports/stock`) y extensión `SubscriptionPublicApi.getAccessAnalytics(...)` respetando zona horaria de sucursal y límites Spring Modulith (`Backend 339 @Test / SpotBugs 0`) | `AnalyticsReportsIntegrationTest.java` (`1` `@Test`), `RestaurantModularityTests.java` (`4` `@Test`) |
| **TC-S10-009** | N2 / N3 | Gráfica SVG compartida `<app-interactive-bar-chart>`, directorio + liquidaciones `/coaches` y centro Screen-First `/reports` (gráficos, tablas, filtros en vivo e impresión bajo demanda; `Frontend ng lint + 72 specs / 584 tests + ng build`) | `interactive-bar-chart.component.spec.ts` (`2`), `coaches.service.spec.ts` (`2`), `reports.service.spec.ts` (`1`), `coaches.component.spec.ts` (`2`), `reports.component.spec.ts` (`2`), `navigation-registry.service.spec.ts` (`4`) |
| **TC-S10-010** | N2 / N3 | Corrección menú `GYM` (`"/users/roles"` + `gym-coaches` `/coaches`, alias `/roles` en `app.routes.ts`) y contraste `.sidebar-group-active`/`.sidebar-child-active` en `forest-light` (`Backend 339 @Test / SpotBugs 0`, `ERP 72 specs / 586 tests`) | `BackofficeVerticalIntegrationTest.java` (`4` `@Test`), `app.component.spec.ts` (`23` tests) |
| **TC-S10-011** | N2 | Sincronización de presets `gym-coaches` (`/coaches`), `reports-center` (`/reports`), ícono `pie-chart` y permiso `roles:read` en editor de menús/plantillas del Backoffice (`Backoffice 18 archivos / 42 tests`) | `backoffice-frontend/src/utils/menuBuilder.test.ts` (`2` tests) |
| **TC-S10-012** | N2 | Exclusión en cascada de métodos repetidos en Pago Mixto POS y tope dinámico según `pos.enabled_payment_methods` (`ERP ng lint + 72 specs / 587 tests + ng build`) | `pos.component.spec.ts` (`82` tests) |
| **TC-S10-013** | N2 | Selección correcta en DOM (`[selected]`) del valor persistido en parámetros `ENUM` al recargar F5 (ej. `gym.kiosk_input_strategy = LOCAL_BRIDGE_WS`) y trazas `[KioskBridge]` en consola Chrome (`ERP ng lint + 72 specs / 588 tests + ng build`) | `parameters.component.spec.ts` (`15` tests) |
| **TC-S10-014** | N2 / N3 / Sec | Dispatch `DispatcherType.ASYNC` sin 401 en `/api/v1/access/live-stream` (`SecurityConfig`), lock multi-pestaña en refresh de Backoffice, cámara `<video>` persistente tras check-in, botón táctil grande `Siguiente socio`, dígitos en vivo y filtrado estricto numérico/QR en `KioskComponent` (`Backend 339 @Test / SpotBugs 0`, `ERP 72 specs / 589 tests`, `Backoffice 18 archivos / 42 tests`) | `SubscriptionsAndAccessIntegrationTest.java`, `httpClient.test.ts` (`4` tests), `kiosk-input-strategies.spec.ts` (`5` tests), `gym-views.spec.ts` (`9` tests) |
| **TC-S10-015** | N1 / N3 / Sec | Bloque 2 Backend (`TASK-1011`, `V44`): permiso `subscriptions:assign_without_payment`, validación `SUBSCRIPTION_UNPAID` en `ShiftAuthorizationService` / `AuthorizationController`, rechazo `SUBSCRIPTION_PAYMENT_REQUIRED` para cajero sin permiso y aprobación con autorización remota o PIN de supervisor (`Backend 341 @Test / SpotBugs 0`) | `FlywayMigrationTest.java` (`18` `@Test`), `SubscriptionsAndAccessIntegrationTest.java` (`2` `@Test`), `RestaurantModularityTests.java` (`4` `@Test`) |
| **TC-S10-016** | N1 / N2 | Bloque 2 POS & Cola de Autorizaciones (`TASK-1012`): `PosHeldCartsService` en `localStorage` por terminal/usuario/sucursal, botón `En Espera (N)`, acción `En espera`, modal de confirmación de sobrescritura al retomar y etiqueta/filtro `SUBSCRIPTION_UNPAID` en `<app-authorization-queue>` | `pos-held-carts.service.spec.ts` (`4` tests), `authorization-queue.component.spec.ts` (`8` tests), `pos.component.spec.ts` (`85` tests) |
| **TC-S10-017** | N2 | Bloque 2 Planes (`TASK-1013` / `OBS-035` + `OBS-036`): sección **Reglas de Asignación Automática**, `<app-searchable-select>` de catálogo, creación inline de servicio `SERVICE` equivalente sin inventario y campos de días (`allowedDaysMask`), horarios, tope diario y cobertura multisede (`MULTI_BRANCH`) | `gym-views.spec.ts` (`10`..`12` tests, suite `PlansComponent`) |
| **TC-S10-018** | N2 | Bloque 2 Socios & Recepción (`TASK-1014` / `OBS-032`): plan POS opcional en alta de socio con handoff POS/en espera + badge trial sin modal; y asignación en Recepción en `pageDrawer`, buscadores `<app-searchable-select>`, fecha sugerida post-vigencia (`endDate + 1d`), envío a POS y autorización supervisor PIN/remota (`ERP 73 specs / 600 tests`) | `gym-views.spec.ts` (`12` tests totales) |
| **TC-S10-019** | N1 / N2 / N3 | Correcciones QA Post-Bloque 2 (`BUG-1005`..`BUG-1010`, `V45`): fix `SubscriptionPlanBranch` arg order en `GYM_STANDARD`, `orders_payment_method_check` (`'MIXED'`), `COMMERCIAL_NO_INVENTORY` + layout 2 filas en `PlansComponent`, validación `hasOpenShift()` + tarjeta inline en `MembersComponent` / `ReceptionComponent`, rechazo HTTP `4xx`/`5xx` sin fantasma Dexie en `PosService.checkout()` e inspector `Ver Cola (N)` + panel offline en `CashControlComponent` (`Backend 342 @Test / SpotBugs 0`, `ERP 73 specs / 605 tests`) | `FlywayMigrationTest.java` (`19`), `OnboardingIntegrationTests.java` (`8`), `gym-views.spec.ts` (`13`), `pos.service.spec.ts` (`36`), `pos.component.spec.ts` (`86`), `cash-control.component.spec.ts` (`18`) |
| **TC-S10-020** | N1 / N2 | Refresh proactivo F5 (`BUG-1011`), contraste `.tecton-card` + primitivos `<app-searchable-select>` flotante `fixed` + `<app-step-section>` + `<app-table-pagination>` (`TASK-1016`), rediseño Stitch/paginación/steppers en Planes/Socios/Recepción/Coaches (`TASK-1017`), emojis Compacto/Lista/Favoritos, tope 5 favoritos e iconos/montos ampliados en Confirmar Pago POS (`TASK-1018`) (`ERP 73 specs / 616 tests`, `ng lint` + `ng build` OK) | `auth.interceptor.spec.ts` (`7`), `searchable-select.component.spec.ts` (`3`), `ui-kit.spec.ts` (`9`), `gym-views.spec.ts` (`16`), `coaches.component.spec.ts` (`3`), `pos-favorites.service.spec.ts` (`3`), `pos.component.spec.ts` (`88`) |
| **TC-S10-021** | N1 / N2 / N3 / Sec | Panel in-situ de confirmación de ticket en POS (`TASK-1019`, `V46`): 3D card flip + slide-out en `<aside>`, vista previa HTML exacta en `<iframe sandbox="">` (`LETTER` en miniatura con ampliación, sin selector en POS), adición de catálogo en segundo plano (`Nueva Venta (N en carrito)`), contador `receipt_print_count` (`POST /api/v1/pos/orders/{id}/prints`), evento `RECEIPT_PRINTED`/`RECEIPT_REPRINTED` y badge `🖨️ N` resaltado en ámbar (`N >= 2`) en Control de Caja y Auditoría de Turno (`Backend 344 @Test / SpotBugs 0`, `ERP 73 specs / 618 tests`, `ng lint` + `ng build` OK) | `FlywayMigrationTest.java` (`20`), `PosIntegrationTest.java` (`9`), `pos.component.spec.ts` (`88`), `cash-control.component.spec.ts` (`19`), `shift-sales-detail-view.component.spec.ts` (`6`) |
| **TC-S10-022** | N1 / N2 / N3 / Sec | Motor de Reportería v2 (`TASK-1020`, `V47`): catálogo cerrado `GET /api/v1/reporting/catalog`, persistencia `visual_config`, 7 presets productivos (`POS/SALES_RECEIPT`, `FINANCE/SHIFT_SUMMARY`, `REPORTS/ANALYTICS_TABLE`), intérprete AST seguro sin `eval` (`template-engine.ts`), constructor paramétrico (`template-visual-builder.ts`), editor 50/50 *Diseño Visual + WYSIWYG + HTML/CSS* en `/settings/reporting` con pestañas *Plantillas* vs *Hardware* e hidratación de empresa/sucursal real en POS, Caja (`Imprimir Resumen`), Finanzas (`Imprimir Acta de Turno`) y `/reports` (`Backend 348 @Test / SpotBugs 0`, `ERP 75 specs / 632 tests`, `ng lint` + `ng build` OK) | `FlywayMigrationTest.java` (`21`), `ReportingServiceTest.java`, `template-engine.spec.ts` (`4`), `template-visual-builder.spec.ts` (`4`), `report-print.service.spec.ts` (`11`), `reporting-templates.component.spec.ts` (`7`), `cash-control.component.spec.ts` (`20`), `shift-sales-detail-view.component.spec.ts` (`7`), `reports.component.spec.ts` (`3`) |
| **TC-S10-023** | N4 (E2E POM) | Suite Playwright Sprint 10 (`TASK-1021`): onboarding `GYM_STANDARD`, vistas Compacto/Lista con iconos, Favoritos (`(1/5)`), carrito `En Espera (N)`, Pago Mixto en cascada, confirmación in-situ `pos-confirmation-view` con preview `<iframe>` real y `POST /prints`, badge `🖨️ N` + `Imprimir Resumen` en Control de Caja, Planes + servicio inline, Socios + QR, Recepción (`manual-sub-drawer` + check-in), Coaches (`coach-drawer`), Centro `/reports` y `/settings/reporting` v2 (Visual + WYSIWYG + Hardware) — **certificado live `http://app.localhost` (`V1`–`V47`) + Chromium (`5/5` PASS en `sprint10-operations`, `sprint8-multivertical`, `sprint9b-gym`)** | `frontend/e2e/pages/sprint10.page.ts`, `frontend/e2e/sprint10-operations.spec.ts` (`2`), `frontend/e2e/sprint8-multivertical.spec.ts` (`2`), `frontend/e2e/sprint9b-gym.spec.ts` (`1`) |
| **TC-S10-024** | N1 / N2 | Fix plantillas personalizadas WYSIWYG y térmica Android ESC/POS (`BUG-1012`): preservación de `{{#each}}` dentro de `<table>` en `contenteditable` (`protectTemplateBlocksInTables`/`restoreTemplateBlocksFromDom`), auto-reparación `repairFosterParentedLoops` para plantillas corruptas existentes, codificación ESC/POS fiel de HTML renderizado (`encodeHtmlReceipt` + alineación 3 columnas `P.U.`/`Total`) y reconexión GATT Bluetooth automática en `ThermalPrinterService` (`ERP 76 specs / 639 tests`, `ng lint` + `ng build` OK) | `template-engine.spec.ts` (`6`), `esc-pos-encoder.service.spec.ts` (`3`), `thermal-printer.service.spec.ts` (`2`), `reporting-templates.component.spec.ts` (`8`) |
| **TC-S10-025** | N1 / N2 / N3 | Componentes y campos 100% configurables en constructor visual de plantillas (`TASK-1023`): agregar/quitar/reordenar bloques (`notes`, `customNote`, `signatures`, `kpis`, etc.), toggles `showLegalName`, `showBranchName`, `showModality`, `showCustomer`, `showUnitPrice`, `showSubtotal`, `showDiscounts`, `showNotes`, `showCustomNote`, `subtitle` y variable `notesText` (`ERP 76 specs / 642 tests`, `ng lint` + `ng build` OK, `ReportingServiceTest` + `RestaurantModularityTests` + `SpotBugs` OK) | `template-visual-builder.spec.ts` (`5`), `report-print.service.spec.ts` (`12`), `reporting-templates.component.spec.ts` (`9`), `ReportingServiceTest.java`, `RestaurantModularityTests.java` (`4`) |
| **TC-S10-026** | N1 / N2 | Validación estricta de cupo parametrizado en la misma venta POS (`BUG-1013`): bloqueo al agregar, incrementar `+`, añadir extras/combos o retomar carritos en espera cuando la demanda total del carrito alcanza `currentQuota` (`!isUnlimited`), rechazo de `checkout()` offline excedido y deshabilitación visual de `+` en catálogo y carrito (`ERP 76 specs / 644 tests`, `ng lint` + `ng build` OK) | `pos.service.spec.ts` (`37`), `pos.component.spec.ts` (`89`) |
| **TC-S10-027** | N1 / N2 / N3 / Arq / Sec | Gobernanza transversal de Ciclo de Vida, Soft Delete (`deleted_at`/`deleted_by`), Pre-Flight Impact Modal (`STRICT` vs `COMPATIBLE`) y Archivados/Restauración Oleada 1 (`TASK-1025`–`TASK-1028`, `PB-105`, `ADR-0039`, `V48`): separación ortogonal `isAvailable`/`isActive`/`deletedAt`, SKU inmutable, cierre de fugas inactivos/archivados en POS/Menús/PricingRules, cascade ACID por resolución elegida, restauración pausada y `<app-lifecycle-impact-modal>` en Catálogo, Menús e Inventario (`Backend 363 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 77 specs / 655 tests`, `ng lint` + `ng build` OK) | `Wave1LifecycleLeakTest.java`, `Wave1LifecycleImpactTest.java`, `Wave1LifecycleExecutionIntegrationTest.java`, `RestaurantModularityTests.java` (`4`), `FlywayMigrationTest.java`, `catalog.service.spec.ts` (`23`), `inventory.service.spec.ts` (`8`), `lifecycle-impact-modal.component.spec.ts` (`3`), `catalog.component.spec.ts` (`46`), `daily-menus.component.spec.ts` (`10`), `inventory.component.spec.ts` (`20`) |
| **TC-S10-028** | N1 / N3 / Arq | Saneamiento de Iconos/Permisos de Menú, Consolidación `/company` por pestañas y Papelera RBAC (`TASK-1049`, `PB-108`, `ADR-0040`, `V49`): validación contractual 100% de iconos contra `SOLAR_ICON_REGISTRY` y permisos contra `SystemPermissions`, corrección de `chart-square`/`box-minimalistic`/`buildings-2`/`users-group`/`store` y permisos `GYM`, adición de `company:recycle_bin` + `COMPANY_RECYCLE_BIN` (`/company?tab=trash`), consolidación `USERS_MANAGEMENT`/`ROLES_PRIVILEGES` bajo `/company?tab=...`, migración idempotente `V49` y sincronización en `menuBuilder.ts` (`Backend 366 @Test / SpotBugs 0 / Modulith 4/4`, `Backoffice 18 archivos / 42 tests`, `eslint` + `vite build` OK) | `VerticalProfileMenuContractTest.java` (`2`), `FlywayMigrationTest.java` (`23`), `BackofficeVerticalIntegrationTest.java` (`4`), `RestaurantModularityTests.java` (`4`), `backoffice-frontend/src/utils/menuBuilder.test.ts` (`2`) |
| **TC-S10-029** | N1 / N2 | Hub `⊞ Aplicaciones` (`/apps`), Sidebar Ultra-Limpio de 1 Nivel + Slot `"En uso ahora"`, Post-Login Inteligente y Empresa por Pestañas (`TASK-1050`, `PB-108`, `ADR-0040`): buscador instantáneo de módulos/sub-pestañas, anclajes `localStorage` aislados por tenant/usuario/rubro + restaurar predeterminado, slot temporal animado al abrir módulos no fijados, enrutamiento post-login `1` app vs `>=2` apps (`help-wiki` excluido) en guards + `LoginComponent`, icono offline `'pin'` y consolidación `/company` (`Empresa · Sucursales · Personal · Roles · Papelera`) con redirección de `/roles`/`/users` (`ERP 78 specs / 671 tests`, `ng lint` + `ng build` OK) | `navigation-registry.service.spec.ts` (`10`), `apps-launcher.component.spec.ts` (`4`), `app.component.spec.ts` (`24`), `auth.guard.spec.ts` (`17`), `login.component.spec.ts` (`18`), `company.component.spec.ts` (`9`), `users.component.spec.ts` (`6`), `roles.component.spec.ts` (`4`) |
| **TC-S10-030** | N1 / N2 / N3 / Arq / Sec | Papelera Centralizada en Empresa (`/company?tab=trash`), RBAC Granular `*:delete` y Bloqueo ante Colisión al Restaurar (`TASK-1044`, `PB-105`, `ADR-0039`, `V50`): 9 permisos `*:delete` asignados por defecto solo a `ADMIN_TENANT`/`SUPERADMIN`, índice único parcial en `categories (tenant_id, code_prefix)`, SPI `RecycleBinContributor` / `RecycleBinService`, endpoints `/api/v1/company/recycle-bin` con rechazo `403` sin permiso y `409 Conflict` ante colisión de prefijo/nombre al restaurar, `<app-company-recycle-bin>` en Empresa y retiro de modales locales de Archivados + guardas `catalog:delete`/`inventory:delete` en Catálogo, Menús e Inventario (`Backend 371 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 80 specs / 676 tests`, `ng lint` + `ng build` OK) | `CentralRecycleBinAndRbacIntegrationTest.java` (`4`), `FlywayMigrationTest.java` (`24`), `RestaurantModularityTests.java` (`4`), `recycle-bin.service.spec.ts` (`2`), `company-recycle-bin.component.spec.ts` (`3`), `company.component.spec.ts` (`9`), `catalog.component.spec.ts` (`46`), `daily-menus.component.spec.ts` (`10`), `inventory.component.spec.ts` (`20`) |
| **TC-S10-031** | N3 / Perf / Sec / Arq | Caché Caffeine Multi-Tenant de Menús/RBAC, Invalidación `AFTER_COMMIT`, Intersección `REVOKE` y `ETag`/`304` (`TASK-1047`, `PB-102`, `ADR-0034`): retiro de `ensureSeeded()` del hot-path hacia `ApplicationReadyEvent`, `0` consultas SQL en warm cache via Hibernate Statistics para `getVerticalProfileForTenant`/`resolveAllowedPermissionsForTenant`, desalojo aislado por `tenantId` y por rubro (`findIdsByBusinessVertical`) en `AFTER_COMMIT`, intersección estricta en login y refresh ante programas revocados/ausentes, y `ETag`/`304 Not Modified` en `GET /api/v1/company/vertical-profile` (`Backend 376 @Test / SpotBugs 0 / Modulith 4/4`) | `MenuAndRbacCacheIntegrationTest.java` (`5`), `SelectiveCaffeineCacheIntegrationTest.java` (`3`), `SubscriptionsAndAccessIntegrationTest.java`, `RestaurantModularityTests.java` (`4`) |
| **TC-S10-032** | N1 / N2 / N3 / Arq / Sec | Ciclo de Vida y Soft Delete Oleada 2 — Gimnasio, CRM, Coaches y Motor Comercial (`TASK-1045`, `PB-105`, `ADR-0039`, `V51`): cierre `CUSTOMER_INACTIVE` en check-in sin congelar planes ni revocar tarjetas, cancelación ACID de suscripciones + revocación RFID al archivar socio con índice CI parcial y bloqueo `409` al restaurar, bloqueo de archivo en `membership_plans` con suscripciones vigentes + atajo *Pausar en su lugar* + checkboxes individuales de triggers POS, bloqueo por comisiones `PENDING` en `coaches`, soft delete en `pricing_rules`/`promotions`, 4 `RecycleBinContributor`s y guardas RBAC `*:delete` en Planes, Socios, Coaches y Reglas (`Backend 382 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 80 specs / 679 tests`, `ng lint` + `ng build` OK) | `Wave2LifecycleIntegrationTest.java` (`5`), `FlywayMigrationTest.java` (`25`), `RestaurantModularityTests.java` (`4`), `lifecycle-impact-modal.component.spec.ts` (`4`), `gym-views.spec.ts`, `coaches.component.spec.ts`, `pricing-rules-panel.component.spec.ts` |
| **TC-S10-033** | N1 / N2 / N3 / Arq / Sec | Ciclo de Vida y Soft Delete Oleada 3 — Sucursales, Usuarios, Roles y Plantillas (`TASK-1046`, `PB-105`, `ADR-0039`, `V52`): auditoría solo-deshabilitación para `branches` (`LAST_ACTIVE_BRANCH`, `OPEN_CASH_SHIFT`, `OPEN_SERVICE_SESSION`, `ACTIVE_SINGLE_BRANCH_SUBSCRIPTIONS` + advertencias stock/usuarios + cuota `BRANCHES`), bloqueos `SELF_OPERATION`/`LAST_ACTIVE_ADMIN`/`OPEN_CASH_SHIFT` en pausa y archivo de `app_users` con revocación de sesiones e índices parciales username/email, reasignación atómica `REASSIGN_TO` en `roles` (preservando `role_permissions`), `DETACH_AND_CONTINUE`/`REASSIGN_TO` en `report_templates`, papeleras `SECURITY`/`REPORTING` con rechazo `409` ante colisión y guardas `users:delete`/`roles:delete`/`reporting:delete` en ERP (`Backend 387 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 80 specs / 682 tests`, `ng lint` + `ng build` OK) | `Wave3LifecycleIntegrationTest.java` (`4`), `CompanyIntegrationTests.java`, `FlywayMigrationTest.java` (`26`), `RestaurantModularityTests.java` (`4`), `lifecycle-impact-modal.component.spec.ts` (`5`), `company.component.spec.ts`, `users.component.spec.ts`, `roles.component.spec.ts`, `reporting-templates.component.spec.ts` |
| **TC-S10-034** | N1 / N3 / Perf / Sec | Auditoría de Capacidad Base, Estrés `k6` (`50→300 VUs`), Gate `v1.0.0` (`60→100 VUs`) y Seguridad Bajo Carga (`TASK-1048`, `PB-101`, `ADR-0026`): bloqueo `404` edge Caddy en `/actuator/*` (excepto `/health`), RBAC JWT `401`/`200` en `/actuator/metrics`, `E1` Auth + `429`, `E2` Warm Menú/RBAC (`232.74 req/s`, `1,170` `304`, `p95 = 8.76 ms`), `E3` POS Checkout (`100%` `201`), `E4` Gym Check-in (`100%` `200 GRANTED`), Gate `v1.0.0` (`p95 = 23.21 ms`, `0%` `5xx`), Stress `300 VUs` (`56,662` reqs / `452.12 req/s` / `p95 = 182.49 ms` / `0%` `5xx`), más fixes TDD de self-deadlock HikariCP en `AccessLiveStreamService` y incremento atómico POS sin bloqueo `@Version` en `ShiftMenuItemRepository` (`Backend 393 @Test / SpotBugs 0 / Modulith 4/4`, `run-k6.sh all` PASS) | `scripts/perf/` (`run-k6.sh`, `bootstrap-perf-tenants.py`, `snapshot_actuator.js`, `e1_auth_ratelimit.js`, `e2_menu_rbac_cache.js`, `e3_pos_checkout.js`, `e4_gym_checkin_sse.js`, `suite_gate_and_stress.js`), `informe_capacidad_base_v1.md`, `ActuatorMetricsSecurityIntegrationTest.java` (`1`), `AccessLiveStreamServiceTest.java` (`3`), `DailyMenuServiceUnlimitedQuotaTest.java` (`2`) |
| **TC-S10-035** | N1 / N2 / N3 | Catálogo Completo por Defecto para `GYM` y Modernización Backoffice (`PB-108` Hub `/apps` + `defaultPinnedApps`, `TASK-1051`, `V53`): activación de `CATALOG_MENUS`, `CATALOG_MODIFIERS` y `CATALOG_RECIPES` para `GYM` en `V53`/`ProgramRegistryService`/`VerticalProfileCatalog`; persistencia y consumo en ERP de `defaultPinnedApps` (`NavigationRegistryService`); retiro de `defaultExpanded`/grupos vacíos, nueva vista previa `Sidebar Fijado 1 Nivel` + `Hub Aplicaciones (/apps)` y ordenación de pines por defecto en `VerticalsPage`/`MenuBuilderEditor` (`Backend 395 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 80 specs / 683 tests`, `Backoffice 18 archivos / 44 tests`) | `FlywayMigrationTest.java` (`27`), `VerticalProfileMenuContractTest.java` (`3`), `BackofficeVerticalIntegrationTest.java` (`4`), `navigation-registry.service.spec.ts` (`11`), `VerticalsPage.test.tsx` (`5`), `menuBuilder.test.ts` (`3`) |
| **TC-S10-036** | N1 / N2 / N3 | Resaltado visual en `/apps`, Toggles/Zoom persistente en `/subscriptions/kiosk` y Filtros/Agrupación en `/reports` (`TASK-1052`, `PB-108`, `PB-103`): distinción visual de tarjetas fijadas (`border-primary/50`, chip `Fijada`, pin sólido) en `AppsLauncherComponent`; ocultar/mostrar independiente de tarjetas QR/Cámara (`stopCamera()`) y CI con protección de último panel, escalado para alta resolución y zoom `80%`–`150%` persistido en `localStorage` en `KioskComponent`; agrupación por módulo y explicaciones de negocio (*Stock Actual de Inventario*), gráfico horario y filtros de `customerId`/`fromHour`/`toHour`/`decision` recalculando KPIs y rechazando rangos `400` en `/api/v1/reports/access` (`Backend 396 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 81 specs / 689 tests`, `ng lint` + `ng build` OK) | `AnalyticsReportsIntegrationTest.java` (`2`), `RestaurantModularityTests.java` (`4`), `apps-launcher.component.spec.ts` (`5`), `kiosk.component.spec.ts` (`3`), `gym-views.spec.ts` (`17`), `reports.service.spec.ts` (`2`), `reports.component.spec.ts` (`4`) |
| **TC-S10-037** | N1 / N2 | Retorno inmediato al teclado en `/subscriptions/kiosk` al presionar `Enter` (agente local o teclado estándar) o iniciar nuevo ingreso sin esperar el countdown (`TASK-1053`, `PB-099`): parseo de `ENTER` $\rightarrow$ `KEY_ENTER` en `LocalBridgeWsStrategy`, difusión desde `TrayApplicationContext.cs`, `@HostListener('window:keydown')` (`Enter`/`Escape`) y descarte inmediato en `KioskComponent` sin interferir con el `Enter` previo de envío (`ERP 81 specs / 690 tests`, `ng lint` + `ng build` OK) | `kiosk-input-strategies.spec.ts` (`5`), `kiosk.component.spec.ts` (`4`), `gym-views.spec.ts` (`17`) |
| **TC-S10-038** | N1 / N2 / N3 | Pulido Multi-Módulo (`TASK-1054`, `PB-100`, `V54`): SSOT backend `AccessLabelResolver` en Español (`ALLOWED`/`DENIED`, motivos y credencial) para `CheckInResultDto`, `AttendanceLogDto` y SSE con `<app-badge>` en Vivo/Recepción/Reportes; `V54` `sort_order` (`dishes=100`, `combos=0`) e índices parciales `WHERE deleted_at IS NULL`; POS unificado en categorías reales (`orderedPosItems`, Dexie `v6`, Combos en Top-5 Favoritos); Catálogo con `<app-drawer>` (3 pasos + BOM en Paso 2), `+ Crear categoría "Combos"`, paginación, Solar icons, `<app-badge>` y `Deshabilitar`/`Habilitar`; Lista de Ventas `<app-drawer>` 2 pasos con selector semanal único sincronizado; Inventario `<app-drawer>` + `<app-searchable-select>` por SKU parcial en Carga Múltiple; Finanzas `<app-drawer>` (Cierre Ciego modal) y vocabulario `"Lista(s) de Ventas"` (`Backend 398 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 81 specs / 699 tests`, `ng lint` + `ng build` OK) | `FlywayMigrationTest.java` (`28`), `ComboIntegrationTests.java` (`3`), `SubscriptionsAndAccessIntegrationTest.java` (`3`), `AnalyticsReportsIntegrationTest.java` (`2`), `DailyMenuAndServiceSessionIntegrationTests.java` (`7`), `RestaurantModularityTests.java` (`4`), `repositories.spec.ts` (`10`), `pos.component.spec.ts` (`90`), `catalog.component.spec.ts` (`49`), `daily-menus.component.spec.ts` (`11`), `inventory.component.spec.ts` (`22`), `finance.component.spec.ts` (`21`), `gym-views.spec.ts`, `reports.component.spec.ts`, `live-attendance-sse.service.spec.ts` |
| **TC-S10-039** | N1 / N2 / N3 / Arq | **Personal Multi-Vertical, Horarios y Turnos, y Compensación Operativa Etapa 1 (`TASK-1056`–`TASK-1061`, `PB-109`, `PB-110`, `ADR-0041`, `V55`):** migración `V55` (8 tablas nuevas + migración de `coaches`/`coach_commission_entries` + 9 permisos + programas `STAFF_MANAGEMENT`/`SCHEDULING_CALENDAR` + `EQUIPO Y HORARIOS` y `Empresa → Usuarios` en Backoffice/ERP); módulo `modules.staff` + `StaffArchiveGuard` + Papelera `STAFF`; módulo `modules.scheduling` (disciplinas `DIRECTED_CLASS`/`OPEN_AREA`/`is_default_open`, salones, plantillas, proyección semanal/cronológica con excepciones y solapamientos, Papelera `SCHEDULING`); parámetros `scheduling.attendance_dedup_minutes` (default `60`) y `staff.attendance_enforcement_mode`; módulo `modules.compensation` (`AttendanceDeduplicator`, `ShiftAttendanceEvaluator`, `CompensationCalculator`, cortes `DRAFT→APPROVED→PAID/VOIDED`) + puente `modules.analytics` + retiro de `modules.coaches` y `features/coaches/`; pantallas `/scheduling` y `/staff` con drawers y modales críticos en Español (`Backend 401 @Test / SpotBugs 0 / Modulith 4/4`, `ERP 84 specs / 706 tests`, `Backoffice 18 archivos / 44 tests`) | `StaffMemberIntegrationTest.java`, `ScheduleCalendarProjectorTest.java`, `SchedulingIntegrationTest.java`, `AttendanceDeduplicatorTest.java`, `CompensationIntegrationTest.java`, `VerticalProfileMenuContractTest.java` (`3`), `BackofficeVerticalIntegrationTest.java` (`4`), `CentralRecycleBinAndRbacIntegrationTest.java` (`4`), `SystemParameterCatalogTest.java`, `RestaurantModularityTests.java` (`4`), `staff.service.spec.ts` (`2`), `scheduling.service.spec.ts` (`2`), `compensation.service.spec.ts` (`2`), `scheduling.component.spec.ts` (`4`), `staff.component.spec.ts` (`3`), `wiki.component.spec.ts` (`3`), `reports.component.spec.ts` (`4`), `company.component.spec.ts`, `navigation-registry.service.spec.ts`, `menuBuilder.test.ts` (`3`) |
| **TC-S10-040** | N1 / N2 / N3 / Sec / Arq | **Motor Agnóstico, Asíncrono y Orientado a Eventos de Correo Transaccional + Housekeeping Configurable (`TASK-1033`, `PB-106`, `ADR-0042`, `V57`):** migración `V57` (`mail_provider_config`, `mail_templates`, `mail_messages`, `mail_delivery_attempts` y 4 claves `housekeeping.*_retention_days` en `platform_settings`); publicación desacoplada vía `TransactionalMailRequestedEvent` + `MailEventListener` ACID + `TransactionSynchronization.afterCommit` $\rightarrow$ `MailOutboxDispatcher` en Virtual Threads + worker con backoff exponencial configurable (`1–10` intentos) y auditoría detallada por intento; cifrado AES-256-GCM (`MailCredentialCrypto`), interpolador seguro anti-SSTI/XSS (`SafeMailTemplateRenderer`), redacción automática de enlaces sensibles (`AUTH_PASSWORD_RESET`), modo Sandbox QA, RBAC `/api/v1/backoffice/mail/*` (`SUPERADMIN` vs `PLATFORM_OPERATOR` vs tenant `401`/`403`), consola Backoffice `/platform/mail` + filtro `HOUSEKEEPING` y purga configurable en `DatabaseHousekeepingService` (`Backend 415 @Test / SpotBugs 0 / Modulith 4/4`; `Backoffice 19 archivos / 45 tests`, `eslint` + `vite build` OK) | `MailCredentialCryptoTest.java` (`2`), `SafeMailTemplateRendererTest.java` (`2`), `MailEngineIntegrationTest.java` (`5`), `BackofficeMailControllerIntegrationTest.java` (`1`), `DatabaseHousekeepingServiceTest.java` (`2`), `PlatformSettingsServiceImplTest.java` (`3`), `FlywayMigrationTest.java` (`29`), `RestaurantModularityTests.java` (`4`), `backoffice-frontend/src/pages/MailPage.test.tsx` (`1`) |
| **TC-S10-041** | N2 / N3 | **CRM Clientes — Campo opcional `address` (`TASK-1065`, `V58`):** persistencia/actualización `address VARCHAR(255) NULL` (`trim` + blanco $\rightarrow$ `null` + rechazo `400` > 255 caracteres), preservación exacta de ceros iniciales en `document_number` (`VARCHAR(40)`) para cédulas extranjeras e input opcional en crear/editar de `MembersComponent` (`Backend 417 @Test / SpotBugs 0 / Modulith 4/4`; `ERP ng lint + gym-views.spec.ts 18/18 + ng build OK`) | `FlywayMigrationTest.java` (`30`), `CustomerIntegrationTest.java` (`2`), `gym-views.spec.ts` (`18`) |
| **TC-S10-042** | N1 / N2 / N3 / Sec | **Recuperación de Contraseña + Bienvenida Onboarding vía Motor de Correo (`TASK-1034`, `PB-106`, `V59`):** migración `V59__password_reset_tokens.sql` compatible con housekeeping, anti-enumeración en `POST /api/v1/auth/forgot-password`, token opaco SHA-256 de un solo uso con expiración configurable (`30 min`), invalidación de tokens previos, rechazo de token expirado/replay/clave corta, revocación de sesiones previas al restablecer, limpieza `mustChangePassword`, rate limit en `AuthRateLimitFilter`, encolado automático `ONBOARDING_WELCOME` con enlace `/t/:slug` al registrar negocio, URL pública Twelve-Factor `app.public-base-url`, y pantallas Angular `/auth/forgot-password`, `/auth/reset-password` + enlace en Login (`Backend 422 @Test / SpotBugs 0 / Modulith 4/4`; `ERP 87 specs / 721 tests + ng lint + ng build`; `run-security-scan.sh --quick` `failures=0`) | `FlywayMigrationTest.java` (`31`), `PasswordResetIntegrationTest.java` (`3`), `OnboardingIntegrationTests.java` (`9`), `forgot-password.component.spec.ts` (`4`), `reset-password.component.spec.ts` (`4`), `auth.service.spec.ts` (`10`), `auth.interceptor.spec.ts` (`5`) |
| **TC-S10-043** | N2 / N3 | **Verificación discreta de versión desplegada (`TASK-1064`, `PB-106`):** `GET /api/v1/public/version` responde `200` sin autenticación exponiendo únicamente `version` y `commit` corto; etiqueta discreta en `AuthShellComponent`/footer global del ERP (`AppVersionService`, tolerante offline) y en `LoginPage`/`AppLayout` del Backoffice (`useAppVersion`) | `PublicVersionControllerTest.java` (`1`), `app-version.service.spec.ts` (`2`), `login.component.spec.ts` (`18`) |
| **TC-S10-044** | N1 / N2 / N3 | **Kiosko — Fechas de vencimiento de hasta 2 planes (`TASK-1067`, `PB-099`, `ADR-0006`):** `ActivePlanExpiryDto` y `CheckInPolicyEngine.extractDisplayPlans(...)` sin queries adicionales (top 2 activos/gracia ordenados ascendentemente por `endDate`, preservación de pack recién agotado y fallback a hasta 2 vencidos en `DENIED`), render orgánico `Vence el dd/MM/yyyy` / `Venció el dd/MM/yyyy` + saldo en `KioskComponent` | `SubscriptionDomainEngineTest.java` (`7`), `SubscriptionsAndAccessIntegrationTest.java` (`3`), `RestaurantModularityTests.java` (`4`), `kiosk.component.spec.ts` (`6`) |
| **TC-S10-045** | N2 | **Socios — Cámara nativa + recorte/compresión WebP `1:1` obligatorios (`TASK-1068`, `ADR-0021`):** `CameraCaptureModalComponent` (`getUserMedia`, error de permiso, stop de tracks, captura a `File`), `ImageCropperModalComponent` parametrizable (`1:1`, título/aria-label/subtítulo) y enrutamiento de archivo + cámara por WebP `400×400` antes de subir (crear con preview y subida automática post-creación, y editar) en `MembersComponent` | `camera-capture-modal.component.spec.ts` (`3`), `image-cropper-modal.component.spec.ts` (`7`), `gym-views.spec.ts` (`19`) |
