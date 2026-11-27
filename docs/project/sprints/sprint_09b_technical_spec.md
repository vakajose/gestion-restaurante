---
title: "Sprint 9B — Especificación Técnica Consolidada (Design System v3.1, POS Agnóstico y Vertical Gimnasio MVP v1)"
category: "sprints"
sprint: 9
status: "approved-for-build"
tags:
  - sprint-9b
  - sdd
  - spec-first
  - gym
  - pos
  - customers
  - subscriptions
  - design-system
last_updated: "2026-11-27"
---

# 📐 Sprint 9B — Especificación Técnica Consolidada (`TASK-906A`–`TASK-911`)

> **Estado:** `ESPECIFICACIÓN CONGELADA (Fase 2 SDD ✅) — Pendiente Orden Explícita del Usuario para Iniciar Fase 3 (Construcción)`  
> **Rama Base:** `feat/sprint-9b-gym` *(con Track 9A `TASK-901`–`TASK-905` + `BUG-901` ya absorbido)*  
> **ADRs Vinculados:** [ADR-0037](../../adr/0037_design_system_v31_curated_themes_transparent_shell_and_drawers.md) | [ADR-0038](../../adr/0038_agnostic_pos_services_customers_and_cohesive_subscriptions_access.md)  
> **Referencia Visual Stitch:** [`sprint_09b_ux_stitch_prompts.md`](./sprint_09b_ux_stitch_prompts.md) *(HTMLs locales en `./tmp/` ignorados en `.gitignore`)*

---

## 1. Migraciones Flyway Reservadas (`V35`–`V37`)

*(Track 9A utilizó `V33` y `V34`; Sprint 9B arranca limpiamente en `V35`.)*

### 1.1 `V35__agnostic_pos_item_type_and_order_customer.sql` (`TASK-907`)
- **`dishes`:**
  - `ADD COLUMN IF NOT EXISTS item_type VARCHAR(20) NOT NULL DEFAULT 'PHYSICAL_PRODUCT'` (`CHECK (item_type IN ('PHYSICAL_PRODUCT', 'SERVICE'))`).
- **`orders`:**
  - `ADD COLUMN IF NOT EXISTS customer_id UUID NULL` *(referencia lógica sin FK cruzada entre módulos)*.
  - `CREATE INDEX IF NOT EXISTS idx_orders_tenant_customer ON orders(tenant_id, customer_id) WHERE customer_id IS NOT NULL`.
- **Cero columnas/metadata de suscripciones en `order_items`.**

### 1.2 `V36__customers_and_fitness_profiles.sql` (`TASK-908`)
- **`customers`** (tabla transversal multi-vertical):
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`, `tenant_id UUID NOT NULL`, `home_branch_id UUID NULL`, `document_type VARCHAR(20) NOT NULL DEFAULT 'CI'` (`CI` \| `NIT` \| `PASSPORT` \| `OTHER`), `document_number VARCHAR(40) NULL`, `full_name VARCHAR(150) NOT NULL`, `phone VARCHAR(30) NULL`, `email VARCHAR(150) NULL`, `birth_date DATE NULL`, `photo_url VARCHAR(500) NULL`, `notes TEXT NULL`, `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'` (`ACTIVE` \| `INACTIVE`), `version BIGINT NOT NULL DEFAULT 0`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
  - Índice único parcial: `UNIQUE (tenant_id, UPPER(TRIM(document_number))) WHERE document_number IS NOT NULL AND TRIM(document_number) <> ''`.
  - Índice de búsqueda rápida: `(tenant_id, status, LOWER(full_name))`.
- **`customer_fitness_profiles`** (extensión 1:1 opcional solo para vertical `GYM`):
  - `customer_id UUID PRIMARY KEY REFERENCES customers(id) ON DELETE CASCADE`, `tenant_id UUID NOT NULL`, `emergency_contact_name VARCHAR(120) NULL`, `emergency_contact_phone VARCHAR(30) NULL`, `medical_notes TEXT NULL`, `medical_clearance_until DATE NULL`, `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
  - *(Peso/Altura/Objetivo no se crean en `V36`; quedan diferidos a `PB-097` y se muestran como tarjeta "Próximamente" de solo lectura en el Drawer).*

### 1.3 `V37__subscriptions_access_credentials_and_attendance.sql` (`TASK-909` + `TASK-910`)
> **Nota de colisión resuelta (`V37`):** El módulo plataforma (`modules.backoffice`) ya ocupaba la tabla `subscription_plans` y los beans `subscriptionPlanRepository` / `subscriptionPlanController`. Para evitar conflictos de JPA/Spring Boot, las tablas del dominio de membresías en `modules.subscriptions` usan nombres `membership_plans`, `membership_plan_branches` y `membership_plan_triggers`, con entidad `@Entity(name = "MemberSubscriptionPlan")` y beans `memberSubscriptionPlanRepository` / `memberSubscriptionPlanController`, conservando intacta la API REST pública `/api/v1/subscription-plans`.

- **`membership_plans`:**
  - `id UUID PRIMARY KEY`, `tenant_id UUID NOT NULL`, `name VARCHAR(120) NOT NULL`, `description TEXT NULL`, `plan_mode VARCHAR(20) NOT NULL` (`DURATION` \| `SESSION_PACK`), `duration_days INT NULL`, `total_sessions INT NULL`, `branch_scope VARCHAR(25) NOT NULL DEFAULT 'SINGLE_BRANCH'` (`SINGLE_BRANCH` \| `ALL_BRANCHES` \| `MULTI_BRANCH`), `default_branch_id UUID NULL`, `allowed_days_mask VARCHAR(20) NOT NULL DEFAULT 'MON,TUE,WED,THU,FRI,SAT,SUN'`, `allowed_time_from TIME NULL`, `allowed_time_to TIME NULL`, `max_checkins_per_day INT NULL`, `allow_freeze BOOLEAN NOT NULL DEFAULT FALSE`, `max_freeze_days INT NOT NULL DEFAULT 0`, `selection_priority INT NOT NULL DEFAULT 100`, `is_active BOOLEAN NOT NULL DEFAULT TRUE`, `version BIGINT NOT NULL DEFAULT 0`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
- **`membership_plan_branches`:** `(plan_id UUID REFERENCES membership_plans(id) ON DELETE CASCADE, tenant_id UUID NOT NULL, branch_id UUID NOT NULL, PRIMARY KEY (plan_id, branch_id))`.
- **`membership_plan_triggers`** (`N:M`, referencias lógicas sin FK hacia `catalog`):
  - `id UUID PRIMARY KEY`, `tenant_id UUID NOT NULL`, `plan_id UUID NOT NULL REFERENCES membership_plans(id) ON DELETE CASCADE`, `trigger_source VARCHAR(30) NOT NULL` (`CATALOG_ITEM` \| `CUSTOMER_ONBOARDING`), `catalog_item_id UUID NULL`, `catalog_item_kind VARCHAR(20) NULL` (`DISH` \| `COMBO`), `quantity_multiplier INT NOT NULL DEFAULT 1`, `is_active BOOLEAN NOT NULL DEFAULT TRUE`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
- **`customer_subscriptions`:**
  - `id UUID PRIMARY KEY`, `tenant_id UUID NOT NULL`, `branch_id UUID NOT NULL`, `customer_id UUID NOT NULL` *(ref. lógica)*, `plan_id UUID NOT NULL REFERENCES membership_plans(id)`, `source_order_id UUID NULL` *(ref. lógica)*, `source_order_item_id UUID NULL` *(ref. lógica)*, `status VARCHAR(20) NOT NULL` (`SCHEDULED` \| `ACTIVE` \| `FROZEN` \| `EXPIRED` \| `CANCELLED`), `start_date DATE NOT NULL`, `end_date DATE NOT NULL`, `initial_sessions INT NULL`, `remaining_sessions INT NULL`, `used_count INT NOT NULL DEFAULT 0`, `cancelled_reason VARCHAR(200) NULL`, `cancelled_by UUID NULL`, `cancelled_authorized_by UUID NULL`, `cancelled_at TIMESTAMPTZ NULL`, `version BIGINT NOT NULL DEFAULT 0`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
  - Índice principal: `(tenant_id, customer_id, status, end_date)`.
- **`subscription_freezes`:**
  - `id UUID PRIMARY KEY`, `tenant_id UUID NOT NULL`, `subscription_id UUID NOT NULL REFERENCES customer_subscriptions(id) ON DELETE CASCADE`, `freeze_start_date DATE NOT NULL`, `freeze_end_date DATE NOT NULL`, `days_extended INT NOT NULL`, `reason TEXT NULL`, `created_by UUID NOT NULL`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.
- **`access_credentials`** (`1:N` por cliente, lista para Nivel 2):
  - `id UUID PRIMARY KEY`, `tenant_id UUID NOT NULL`, `customer_id UUID NOT NULL`, `credential_type VARCHAR(25) NOT NULL` (`QR_DIGITAL` \| `RFID_CARD` \| `BIOMETRIC_HASH`), `credential_value VARCHAR(128) NOT NULL`, `label VARCHAR(60) NULL`, `is_active BOOLEAN NOT NULL DEFAULT TRUE`, `issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `revoked_at TIMESTAMPTZ NULL`.
  - Índice único: `UNIQUE (tenant_id, credential_value) WHERE is_active = TRUE`.
- **`attendance_logs`:**
  - `id UUID PRIMARY KEY`, `tenant_id UUID NOT NULL`, `branch_id UUID NOT NULL`, `customer_id UUID NULL`, `subscription_id UUID NULL REFERENCES customer_subscriptions(id)`, `credential_type VARCHAR(25) NOT NULL` (`CI` \| `QR_CAMERA` \| `MANUAL` \| `OFFLINE_SYNC`), `credential_value_masked VARCHAR(64) NULL`, `decision VARCHAR(25) NOT NULL` (`GRANTED` \| `GRANTED_GRACE` \| `DENIED` \| `OFFLINE_OPTIMISTIC`), `denial_reason VARCHAR(40) NULL`, `client_event_id UUID NULL UNIQUE` *(idempotencia de sync offline)*, `checked_in_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `registered_by UUID NULL`.
  - Índice: `(tenant_id, branch_id, checked_in_at DESC)`.

---

## 2. Parámetros del Sistema (`SystemParameter` — `ADR-0008` / `ADR-0025`)

| Clave | Default | Valores / Propósito |
| :--- | :---: | :--- |
| `pos.order_mode_visibility` | Por vertical (`RESTAURANT`: `ALWAYS`, `GYM`: `NEVER`, `RETAIL`: `NEVER`) | `NEVER` \| `ONLY_PREPARED_ITEMS` \| `ALWAYS` — controla cuándo aparece el selector de modalidad de pedido en POS. |
| `pos.enabled_order_modes` | `DINE_IN,TAKEOUT,PICKUP,DELIVERY` | Subconjunto CSV de modalidades habilitadas por negocio/sucursal (ej. Retail: `PICKUP,DELIVERY`). |
| `gym.subscription_default_start_strategy` | `QUEUE_AFTER_CURRENT` | `QUEUE_AFTER_CURRENT` \| `IMMEDIATE` al emitir `OrderPaidEvent`. |
| `gym.subscription_cancel_used_policy` | `REQUIRE_ADMIN_AUTH` | `REQUIRE_ADMIN_AUTH` \| `BLOCK_USED_CANCELLATION` cuando `used_count > 0`. |
| `gym.access_grace_days` | `0` | Días de gracia tras `end_date` (`GRANTED_GRACE`). |
| `gym.subscription_expiring_warning_days` | `5` | Ventana para alerta ámbar y filtro *"Por vencer"*. |
| `gym.access_antipassback_minutes` | `5` | Ventana anti-rebote en minutos. |
| `gym.access_antipassback_mode` | `LIMITED_ONLY` | `LIMITED_ONLY` \| `ALL_PLANS` \| `DISABLED` (por defecto solo protege planes con cupo/sesiones). |
| `gym.access_multiplan_selection_strategy` | `PRESERVE_LIMITED_FIRST` | `PRESERVE_LIMITED_FIRST` (FEFO en packs) \| `CONSUME_LIMITED_FIRST`. |
| `gym.access_offline_mode` | `READ_ONLY_CACHE` | `READ_ONLY_CACHE` \| `OPTIMISTIC_ALLOW` (`OFFLINE_OPTIMISTIC`). |
| `gym.kiosk_auto_reset_seconds` | `5` | Segundos antes de reiniciar la tarjeta de resultado en `/gym/kiosk`. |

---

## 3. Permisos RBAC (`SystemPermissions`) y Capabilities Verticales

### 3.1 Nuevos Permisos Granulares
- **Clientes:** `customers:read`, `customers:write` *(alta, edición, activar/inactivar)*.
- **Planes (Configuración):** `subscription_plans:read`, `subscription_plans:write`.
- **Suscripciones (Operación):** `subscriptions:read`, `subscriptions:manage`, `subscriptions:freeze`, `subscriptions:cancel_used`.
- **Asistencia / Acceso:** `access:checkin`, `access:checkin_kiosk` *(ya reconocido por `IdleTimerService` en `ADR-0035`)*, `access:live_feed`, `access:logs_read`.

### 3.2 `VerticalCapabilitiesDto` (`TASK-911`)
Extender con `hasCustomers`, `hasSubscriptions`, `hasAccessControl` (retrocompatible en `RESTAURANT` con `hasCustomers: true` opcional para directorio/facturación futura, y `hasSubscriptions: false`, `hasAccessControl: false`; en `GYM`: todas en `true` + `enabled = true`, `comingSoon = false`).

---

## 4. Contratos `.api`, Eventos y Endpoints REST

### 4.1 Eventos Modulith
- `OrderPaidEvent` (`pos.api`): añade `UUID customerId` *(nullable)* y `UUID orderItemId` en `OrderItemSummary`.
- `OrderCancelledEvent` (`pos.api`): añade `UUID customerId` y `UUID authorizedBy`.
- `CustomerCreatedEvent` (`customers.api`): `(eventId, tenantId, branchId, customerId, fullName, createdAt)`.
- `AccessCheckInRecordedEvent` (`subscriptions.api`): payload completo para SSE (`logId`, `tenantId`, `branchId`, `customerId`, `customerName`, `customerPhotoUrl`, `credentialType`, `decision`, `denialReason`, `planName`, `daysRemaining`, `remainingSessions`, `checkedInAt`).

### 4.2 Endpoints Principales
- **Customers (`/api/v1/customers`):** `GET` (búsqueda paginada + filtros de estado/CI/teléfono + directorio ligero `/directory` para caché Dexie), `POST`, `GET /{id}`, `PUT /{id}`, `PATCH /{id}/status`, `POST /{id}/photo` (sirviendo bajo `/uploads/customers/**` endurecido en Backend/Nginx/Caddy).
- **Plans (`/api/v1/subscription-plans`):** `GET`, `POST`, `PUT /{id}`, `PATCH /{id}/status`, `PUT /{id}/triggers` *(gestión `N:M`)*.
- **Customer Subscriptions (`/api/v1/subscriptions`):** `GET` (filtros por socio, `expiringSoon`, `status`, KPIs resumen), `POST /manual` *(asignación directa/cortesía)*, `PATCH /{id}/start-date` *(solo si `usedCount == 0`)*, `POST /{id}/freeze`, `POST /{id}/unfreeze`, `POST /{id}/cancel`.
- **Credentials & Access (`/api/v1/access`):**
  - `GET /credentials/customer/{customerId}`, `POST /credentials/customer/{customerId}/qr/regenerate`
  - `POST /check-in` *(CI o QR — ejecuta Chain + Specification + Strategy en 1 transacción ACID)*
  - `POST /check-in/sync-offline` *(sincronización idempotente de registros `OFFLINE_OPTIMISTIC`)*
  - `GET /logs` *(bitácora filtrable + conteo ingresos del día)*
  - `GET /live-stream` *(SSE `text/event-stream` con `X-Accel-Buffering: no`, consumido vía `fetch()` streaming + `Authorization: Bearer`)*.

---

## 5. Mapa UI / Stitch $\rightarrow$ Angular 22 Zoneless (`TASK-906A` + `TASK-907`–`TASK-911`)

1. **Shell Global (`app.component` + `ThemeService v3.1` + `NavigationRegistryService`):**
   - 4 temas curados (`tecton-light`, `tecton-dark`, `forest-light`, `forest-dark`) con tokens CSS dinámicos (`canvas` $\rightarrow$ `surface` $\rightarrow$ `surface-muted`, `primary`, `accent`).
   - Topbar transparente con cápsulas flotantes (`[☰]`, `[● Sucursal]`, `Tour Guiado`, `🎨 Temas`, `🌙 Claro/Oscuro`, y condicional `● Ingresos en Vivo`). Perfil se mantiene abajo a la izquierda del Sidebar.
   - Mini-Rail `76px` con `shortLabel` debajo del icono `<app-icon>`.
   - Sidebars absolutos push-viewport `100vh` mutuamente excluyentes (`ProductTourComponent` ↔ `LiveAttendanceSidebarComponent`).
   - Nuevo `<app-drawer>` relativo al contenedor (debajo del Topbar) con soporte de navegación en vivo en modo vista y guard de confirmación cuando `isDirty === true` en modo edición.
   - 100% iconos SVG locales en `<app-icon>` (agregando los SVGs necesarios de Stitch y reduciendo emojis).
2. **POS Universal (`pos.component`):**
   - Sin título `h1` en Topbar; badge contextual de turno en Topbar.
   - Catálogo unificado con badges claros (`Servicio`, `Plato` con indicador de modificadores, `Stock: N`).
   - Panel derecho de **3 vistas *in-place*** (Carrito con selector de socio/cliente y método de pago discreto $\rightarrow$ Modificadores del plato $\rightarrow$ Cobrar Comanda con 4 tarjetas de método de pago, presets de efectivo y vuelto), manteniendo combos, descuentos granulares, reglas de precios y Dexie offline para todos los rubros.
   - Selector `Modo de Pedido` gobernado por `pos.order_mode_visibility` y `pos.enabled_order_modes`.
3. **Socios (`/gym/members`):**
   - 4 KPIs, búsqueda + pills de estado, tabla limpia y `<app-drawer>` relativo (`540px`) con acciones rápidas (*Renovar en POS*, *WhatsApp `wa.me`*, *Registrar Ingreso*), tabs (*Suscripciones Multi-Plan*, *Carnet QR* descargable PNG + regenerar, *Asistencias*, *Perfil Fitness*) y tarjeta visual **"Seguimiento y Perfil Fitness (Peso / Altura / Objetivo)" en estado deshabilitado gris con badge "Próximamente"** (`PB-097`).
4. **Planes (`/gym/plans`):**
   - Grid 2 columnas de tarjetas de planes + `<app-drawer>` relativo (`560px`) con 3 secciones progresivas, disparadores `N:M` (POS + Pase de prueba automático) y acceso para crear servicio en Catálogo reutilizando el componente existente.
5. **Recepción (`/gym/reception`) + Kiosco (`/gym/kiosk`):**
   - Vista completa de Recepción (`access:checkin`) con marcación rápida CI/QR y bitácora del día.
   - Vista Kiosco (`access:checkin_kiosk`, `fullscreenShell: true`) con escáner cámara QR (`html5-qrcode` o `@zxing/browser` ligero evaluado al implementar) + teclado táctil CI + tarjeta Verde/Ámbar/Rojo con barra de auto-reinicio + **botón discreto de Cerrar Sesión** para salida controlada del operador.

---

## 6. Plan de Ejecución por Olas (Listo para Orden de Inicio)

- **Ola 1B — Cimientos Visuales & POS Agnóstico:** `TASK-906A` (Design System v3.1 + 4 Temas `60-30-10` + Shell Transparente + Mini-Rail + `<app-drawer>` + SVGs offline) y `TASK-907` (`V35` + POS/Catálogo Agnósticos + 3 vistas *in-place* + `pos.order_mode_*`).
- **Ola 2B — Dominio Backend `customers` & `subscriptions`:** `TASK-908` (`V36` + `/uploads/customers/**`) y `TASK-909` + `TASK-910` Backend (`V37` + motores State/Specification/Strategy/Chain + SSE + permisos RBAC + parámetros `gym.*`).
- **Ola 3B — Vistas Frontend `GYM` (Fieles a Stitch):** Socios + Drawer + Carnet QR, Planes + Drawer `N:M`, Recepción, Sidebar Vivo SSE Push-Viewport y Kiosco `/gym/kiosk` (con logout y contingencia offline).
- **Ola 4B — Integración Vertical `GYM`, Calidad y Sync-Always:** `TASK-911` (Onboarding presets, menú dinámico, Quick Wins), suite completa N1–N4 (incluyendo `RestaurantModularityTests`, `FlywayMigrationTest`, regresión E2E Restaurante + E2E Gimnasio), DevSecOps `--quick` y sincronización documental (`doc-architect`).
