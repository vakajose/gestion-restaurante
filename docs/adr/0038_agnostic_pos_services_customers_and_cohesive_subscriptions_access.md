---
title: "ADR-0038: POS Agnóstico (Servicios/Productos), Módulo Transversal Customers y Módulo Cohesionado Subscriptions + Control de Acceso"
category: "adr"
tags:
  - adr
  - modulith
  - pos
  - customers
  - subscriptions
  - access-control
  - gym
  - sse
last_updated: "2026-11-27"
status: "accepted"
---

# ADR-0038: POS Agnóstico (Servicios/Productos), Módulo Transversal `customers` y Módulo Cohesionado `subscriptions` + Control de Acceso

## Contexto

La incorporación del vertical **Gimnasio (`BusinessVertical.GYM`)** requiere vender servicios/membresías junto a snacks y productos físicos en el mismo POS, gestionar clientes multi-rubro, soportar planes complejos con múltiples suscripciones activas por socio y validar accesos en recepción/kiosko en tiempo real — todo ello sin acoplar `modules.pos` ni `modules.catalog` al dominio fitness y preservando el 100% de retrocompatibilidad con `RESTAURANT` y futuro `RETAIL`.

## Decisión

1. **POS y Catálogo 100% Agnósticos (`V35`) — Cero Acoplamiento a Suscripciones:**
   - `dishes` añade únicamente `item_type VARCHAR(20) NOT NULL DEFAULT 'PHYSICAL_PRODUCT'` (`PHYSICAL_PRODUCT` \| `SERVICE`). Una suscripción es un `SERVICE` para el catálogo; el efecto de suscripción pertenece exclusivamente a `modules.subscriptions`.
   - `orders` añade únicamente `customer_id UUID NULL` (referencia lógica sin FK cruzada entre módulos, útil en Gimnasio, Retail y futura facturación por CI/NIT en Restaurante, conservando `customer_name` referencial). **No se añaden columnas ni `metadata` de suscripción a `order_items`.**
   - `OrderPaidEvent` y `OrderCancelledEvent` propagan `customerId` (y cada `OrderItemSummary` preserva `dishId`/`comboId`/`orderItemId`).
   - **Parametrización universal de Modalidad de Pedido en POS (`SystemParameter`):** se desacopla la visibilidad de *En Sala / Llevar / Recoger / Delivery* mediante `pos.order_mode_visibility` (`NEVER` \| `ONLY_PREPARED_ITEMS` \| `ALWAYS`) y `pos.enabled_order_modes` (subconjunto configurable de `DINE_IN,TAKEOUT,PICKUP,DELIVERY`), permitiendo que un Retail habilite `PICKUP,DELIVERY` o un Gimnasio lo desactive o habilite según su negocio.
   - Combos dinámicos, descuentos granulares, precio libre RBAC y reglas automáticas de precios permanecen 100% agnósticos y disponibles en todos los verticales (adaptando únicamente etiquetas por `VerticalProfile`).

2. **Módulo Transversal `modules.customers` (`V36`) con Especialización 1:1 Limpia:**
   - Tabla universal `customers` (`tenant_id`, `home_branch_id`, `document_type`, `document_number` único por tenant cuando no nulo, `full_name`, `phone`, `email`, `birth_date`, `photo_url`, `notes`, `status`).
   - Extensión 1:1 opcional `customer_fitness_profiles` (`emergency_contact_name`, `emergency_contact_phone`, `medical_notes`, `medical_clearance_until`) para evitar columnas `NULL` en Restaurante/Retail. *(Las métricas antropométricas peso/altura/objetivo se difieren a `PB-097` y se muestran en UI como bloque "Próximamente" de solo lectura).*
   - Emite `CustomerCreatedEvent` (habilitando disparadores gratuitos como pases de prueba al alta).
   - Se amplía la whitelist estricta de media (`TASK-814`: `WebConfig`, `SecurityConfig`, Caddy y Nginx) para servir `/uploads/customers/**` bajo las mismas reglas seguras que `/uploads/dishes/**`.

3. **Módulo Cohesionado `modules.subscriptions` (`V37`) — Planes, Disparadores `N:M`, Vigencias y Control de Acceso ACID:**
   - **Alta cohesión en Spring Modulith:** el control de asistencia (`access_credentials`, `attendance_logs`, motor de reglas y SSE) vive cohesionado dentro de `modules.subscriptions` (paquete interno de acceso) porque cada check-in evalúa `subscription_plans`, verifica límites en `attendance_logs` y muta `customer_subscriptions` (`@Version`, `used_count`, `remaining_sessions`) en **una sola transacción ACID local**, evitando llamadas *chatty* entre módulos divididos artificialmente.
   - **Cero FKs físicas entre módulos:** `subscription_plan_triggers` (`N:M`) referencia ítems/combos de catálogo (`CATALOG_ITEM`) o altas de cliente (`CUSTOMER_ONBOARDING`) mediante UUIDs lógicos; `customer_subscriptions.source_order_id` es nullable y lógico (permitiendo pases gratuitos sin venta).
   - **Congelamiento (`subscription_freezes`):** FK directa a `customer_subscriptions(id)`; únicamente pausa el acceso en el rango y prorroga `end_date` (sin pagos parciales ni prorrateos financieros).
   - **Ajuste de fecha de inicio diferida:** al cobrarse en POS se aplica la estrategia por defecto (`gym.subscription_default_start_strategy = QUEUE_AFTER_CURRENT` \| `IMMEDIATE`); mientras `used_count == 0`, el operador puede ajustar `start_date` directo sobre `customer_subscriptions` sin ensuciar `order_items`.
   - **Anulación auditable (cero borrado físico):** ante `OrderCancelledEvent`, si `used_count == 0` pasa automáticamente a `CANCELLED`; si `used_count > 0` obedece `gym.subscription_cancel_used_policy` (`REQUIRE_ADMIN_AUTH` vía motor de autorizaciones de `modules.finance` vs `BLOCK_USED_CANCELLATION`).
   - **Patrones de Diseño del Motor de Validación y Asistencia:**
     - **State Pattern:** transiciones válidas de `CustomerSubscription` (`SCHEDULED` $\rightarrow$ `ACTIVE` $\leftrightarrow$ `FROZEN` $\rightarrow$ `EXPIRED` / `CANCELLED`).
     - **Specification Pattern:** reglas componibles (`StatusAndGraceSpec`, `BranchScopeSpec`, `ScheduleWindowSpec` en `branches.timezone`, `DailyCheckInLimitSpec`, `SessionBalanceSpec`, `AntiPassbackSpec` gobernado por `gym.access_antipassback_mode`: `LIMITED_ONLY` \| `ALL_PLANS` \| `DISABLED`).
     - **Strategy Pattern:** resolución multi-plan configurable (`gym.access_multiplan_selection_strategy`: `PRESERVE_LIMITED_FIRST` default con FEFO en packs vs `CONSUME_LIMITED_FIRST`, más `selection_priority` por plan).
     - **Chain of Responsibility:** pipeline de check-in (identificar por CI o `access_credentials` `1:N` $\rightarrow$ evaluar candidatas $\rightarrow$ seleccionar ganadora o mejor motivo de rechazo $\rightarrow$ consumir/persistir `attendance_logs` $\rightarrow$ emitir `AccessCheckInRecordedEvent`).

4. **Tiempo Real con SSE (`fetch` Streaming) y Contingencia Offline Configurable:**
   - **SSE sobre WebSockets:** el Sidebar Vivo de recepción es estrictamente unidireccional (Servidor $\rightarrow$ Clientes con `access:live_feed`), atraviesa Caddy/Nginx sin *Upgrade* ni broker STOMP y se integra limpiamente con `@TransactionalEventListener(AFTER_COMMIT)` sobre `AccessCheckInRecordedEvent`.
   - **Compatibilidad con `ADR-0035` (JWT solo en RAM):** el cliente Angular consume `GET /api/v1/access/live-stream` mediante `fetch()` streaming con header `Authorization: Bearer` (nunca exponiendo tokens en query string ni logs de proxy).
   - **Contingencia Offline (`gym.access_offline_mode`):** `READ_ONLY_CACHE` (default seguro con directorio cacheado en Dexie) vs `OPTIMISTIC_ALLOW` (deja ingresar sin bloquear puerta y encola `OFFLINE_OPTIMISTIC` en Dexie para sincronización posterior).

## Consecuencias

### Positivas
- DAG estrictamente acíclico verificable por `ApplicationModules.of(RestaurantApplication.class).verify()`: únicamente 2 módulos nuevos (`customers`, `subscriptions`).
- Base POS Retail + Servicios reutilizable casi al 100% para el futuro vertical `RETAIL`.
- `access_credentials` (`1:N`) preparada sin migraciones destructivas para Nivel 2 (múltiples huellas biométricas o tarjetas RFID).

### Riesgos y Mitigaciones
- *Riesgo:* Conexiones SSE abiertas indefinidamente en proxies Nginx/Caddy por buffering HTTP.
- *Mitigación:* Deshabilitar buffering en la ruta SSE (`X-Accel-Buffering: no`, `Cache-Control: no-cache`, *heartbeat* periódico cada 25s y limpieza automática de emitters muertos).

## Documentos Relacionados

- [ADR-0001: Spring Modulith Monolith](./0001_spring_modulith_monolith.md)
- [ADR-0003: Offline-First Dexie Sync](./0003_offline_first_dexie_sync.md)
- [ADR-0006: Datetime & Timezone Handling](./0006_datetime_and_timezone_handling.md)
- [ADR-0035: Sesión Segura HttpOnly y Salvaguardas Kiosko GYM](./0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md)
- [ADR-0037: Design System v3.1 y Shell Transparente](./0037_design_system_v31_curated_themes_transparent_shell_and_drawers.md)
- [Sprint 9B — Especificación Técnica](../project/sprints/sprint_09b_technical_spec.md)
