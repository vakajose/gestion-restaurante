---
title: "04. Esquema de Base de Datos y Catálogo Maestro (PostgreSQL)"
category: "sdd"
tags:
  - sdd
  - database
  - postgresql
  - flyway
  - erd
  - multi-tenant
last_updated: "2026-11-25"
status: "verified"
---

# 04. Esquema de Base de Datos y Catálogo Maestro (PostgreSQL)

> [!NOTE]
> El DDL ejecutable canónico reside en `backend/src/main/resources/db/migration/V1__*.sql` a `V34__*.sql`. Para los diagramas visuales consulta:
> - **ERD Físico ERP & Sistema:** [database_erd.md](../project/architecture/02-domain-and-data/database_erd.md)
> - **ERD y Diccionario Backoffice (`V17`–`V22`, `V25`):** [03_backoffice_database_schema.md](../backoffice/sdd/03_backoffice_database_schema.md) y [domain_and_erd_subscriptions.md](../backoffice/architecture/domain_and_erd_subscriptions.md)

## 1. Convenciones Globales

- **Motor:** PostgreSQL 16+ (H2 en modo PostgreSQL para pruebas unitarias/integración bajo perfil `test`).
- **Claves Primarias:** `UUID` con `gen_random_uuid()`.
- **Precisión Numérica:** Moneda en `NUMERIC(12, 2)` (`NUMERIC(10, 2)` en `delivery_fee`, `NUMERIC(14, 2)` en telemetría agregada); cantidades de insumos y costos unitarios en `NUMERIC(12, 4)`.
- **Fechas y Horas (`ADR-0006`):** Fechas calendario puras en `DATE` (`expenses.expense_date`, `branch_service_sessions.service_date`, `tenant_daily_telemetry.stat_date`, `subscription_charges.due_date`) y timestamps transaccionales en `TIMESTAMPTZ` UTC.
- **Concurrencia y Tenancy:** `@Version` (`version BIGINT DEFAULT 0`) en entidades críticas; denormalización de `tenant_id` y `branch_id` en tablas operativas con índices compuestos.

---

## 2. Catálogo Maestro de las 56 Tablas (`V1`–`V24`)

### A. Tenancy, Seguridad, RBAC y Parametría (12 tablas)
| Tabla | Migración Origen | Propósito Principal |
| :--- | :---: | :--- |
| `tenants` | `V1` (`V3`, `V6`, `V30`) | Empresas registradas (`slug` único, `nit_or_tax_id` nullable con índice único parcial, `logo_url`, `is_active`, `business_vertical` default `'RESTAURANT'`) |
| `user_onboarding_progress` | `V31` | Progreso persistente de la Guía Inicial (`completed_steps_json`, `dismissed`) por `(tenant_id, user_id)` |
| `branches` | `V1` (`V6`) | Sucursales físicas, coordenadas opcionales, `currency` (`BOB`) y `timezone` IANA (`America/La_Paz`) |
| `app_users` | `V1` (`V7`, `V12`, `V16`, `V20`) | Cuentas de usuario (`username` único por tenant, `email` nullable, `role_id`, `role_valid_until`, `must_change_password`, `pin_hash`, `phone_number`, `last_login_at`) |
| `user_preferences` | `V1` | Preferencias por usuario (`theme`, `language`) |
| `roles` | `V3` | Roles dinámicos y de sistema por tenant (`ADMIN_TENANT`, `BRANCH_MANAGER`, `CASHIER`, `KITCHEN`, custom) |
| `role_permissions` | `V3` | Relación de permisos asignados a cada rol |
| `permissions` | `V7` | Catálogo maestro de permisos atómicos del sistema |
| `user_branches` | `V7` | Asignación `N:M` de colaboradores rotativos a sucursales autorizadas |
| `refresh_tokens` | `V8` | Sesiones ERP con hash SHA-256, rotación (`replaced_by_id`) y revocación remota |
| `system_parameter_values` | `V5` | Sparse storage de overrides (`GLOBAL`/`TENANT`/`BRANCH`), `updated_by` y `audit_reason` |
| `tenant_settings` | `V1` | Tabla legada clave-valor por tenant *(mantenida por compatibilidad; reemplazada operativamente por `system_parameter_values`)* |
| `branch_settings` | `V1` | Tabla legada clave-valor por sucursal *(reemplazada operativamente por `system_parameter_values`)* |

### B. Catálogo, Modificadores, Combos y Menús Diarios (18 tablas)
| Tabla | Migración Origen | Propósito Principal |
| :--- | :---: | :--- |
| `categories` | `V1` (`V15`) | Categorías del menú por tenant (`icon`, `sort_order`, `code_prefix` único por tenant) |
| `ingredients` | `V1` | Insumos base (`unit_of_measure`, `min_stock_alert`) |
| `dishes` | `V1` (`V9`, `V14`) | Platos maestros (`branch_id = NULL`) o exclusivos de sucursal, `cloned_from_id`, `inventory_strategy`, `allow_negative_stock_override`, `image_url` |
| `dish_recipes` | `V1` | Ficha técnica de insumos por plato (BOM) |
| `branch_dishes` | `V1` | Disponibilidad y `price_override` de platos maestros por sucursal |
| `combos` | `V4` | Paquetes/combos con precio promocional |
| `combo_items` | `V4` (`V23`) | Bloques de combo (`selection_source`: `FIXED` \| `SPECIFIC_OPTIONS` \| `MENU_COURSE`, `course_type`) |
| `combo_item_options` | `V4` | Platos elegibles y recargos en bloques `SPECIFIC_OPTIONS` |
| `modifier_groups` | `V4` | Grupos de extras/modificadores (`min_selectable`, `max_selectable`, `is_required`) |
| `dish_modifier_groups` | `V4` | Asignación de grupos de modificadores a platos |
| `modifiers` | `V4` (`V11`) | Opciones individuales con precio adicional e impacto opcional a ingrediente (`ingredient_id`, `quantity_consumed`) |
| `daily_menus` | `V9` (`V24`) | Plantillas de menú diario (`day_of_week VARCHAR(120)`, `price_mode`, `package_price`) |
| `daily_menu_items` | `V9` (`V23`) | Platos por tiempo (`course_type`), cupo sugerido, `allow_individual_sale`, `is_unlimited` |
| `daily_menu_combos` | `V23` | Combos habilitados dentro de una plantilla de menú del día |
| `branch_service_sessions` | `V23` | Jornada operativa diaria por sucursal (`FULL_CATALOG` \| `DAILY_MENU`, `CONFIGURED` \| `ACTIVE` \| `CLOSED`) |
| `shift_menu_assignments` | `V9` (`V23`) | Vínculo del menú instanciado al turno o a `branch_service_sessions` |
| `shift_menu_items` | `V9` (`V23`) | Cupos en vivo con bloqueo optimista `@Version`, `is_sold_out`, `allow_individual_sale`, `is_unlimited` |
| `shift_menu_quota_adjustments` | `V9` | Bitácora auditada de ampliaciones/reducciones de cupo en vivo |

### C. Inventario, Compras y Kardex (5 tablas)
| Tabla | Migración Origen | Propósito Principal |
| :--- | :---: | :--- |
| `branch_stock` | `V1` (`V9`) | Existencia física y costo promedio ponderado por sucursal (soporta `ingredient_id` o `dish_id` según estrategia) |
| `kardex_movements` | `V1` (`V9`, `V11`, `V12`) | Libro mayor inmutable de entradas, salidas (`SALE_OUT`, `SALE_CONSUMPTION`), mermas (`WASTE_ADJUSTMENT`), reversiones (`CANCELLATION_REVERSAL`) y ajustes |
| `prepared_dish_buffer` | `V12` | Buffer de platos ya preparados reutilizables tras cancelación (`ALLOW_AUTO_BUFFER_REUSE`) |
| `purchases` | `V1` | *Capacidad futura:* cabecera de compras a proveedores (sin UI/servicio activo aún; `PB-021` / `TASK-636`) |
| `purchase_items` | `V1` | *Capacidad futura:* detalle de compras a proveedores (sin UI/servicio activo aún) |

### D. POS, Promociones, Finanzas y Eventos (12 tablas)
| Tabla | Migración Origen | Propósito Principal |
| :--- | :---: | :--- |
| `orders` | `V1` (`V10`, `V12`, `V13`) | Comandas con `client_transaction_id`, `cash_shift_id`, **`created_by`** (cajero), `order_type`, datos de entrega/delivery, `delivery_fee` y metadatos de anulación |
| `order_items` | `V1` (`V23`) | Líneas de pedido (`dish_id` nullable para combos/paquetes, `combo_id`, `daily_menu_id`, `notes`, `discount_amount`) |
| `order_item_modifiers` | `V4` (`V11`) | Snapshot de modificadores cobrados y su consumo de insumo |
| `order_item_selections` | `V23` | Selecciones concretas elegidas dentro de combos dinámicos o menús armables |
| `promotions` | `V4` | Reglas de descuentos y horarios Happy Hour |
| `promotion_branches` | `V4` | Sucursales habilitadas por promoción |
| `cash_shifts` | `V1` (`V10`, `V12`, `V23`, `V64`) | Turnos de caja (`service_session_id`, `sharing_mode`, totales por medio de pago, `total_cash_refunds`, arqueo y consolidación) |
| `shift_reconciliations` | `V64` | Cuadre por turno y tipo (`CASH` \| `COUNTER`), con nota del cajero y motivo de devolución |
| `shift_participants` | `V64` | Usuarios que vendieron en el turno |
| `shift_events` | `V64` | Historial del turno: hecho, autor, motivo y fecha |
| `expenses` | `V1` | Egresos operativos diarios y gastos de caja menor (`expense_date`, `approval_status`, `evidence_url`) |
| `shift_authorizations` | `V12` (`V63`) | Cola única de autorizaciones (`EXPENSE` \| `ORDER_CANCELLATION` \| `SUBSCRIPTION_UNPAID` \| `WAREHOUSE_EXTRACTION`) con decisión in-situ por PIN o remota y `payload_json`. Toda solicitud `PENDING` bloquea el cierre de turno y de jornada |
| `audit_logs` | `V1` | Tabla reservada para auditoría transversal ERP (`core.audit`) |
| `failed_processes` | `V65` | Procesos de Inventario y Membresías que fallaron, con reintentos, estado y regla vigente al fallar |
| `order_stock_applications` | `V65` | Constancia de que una venta o su anulación ya se procesó en el stock |
| `order_stock_application_lines` | `V65` | Resultado por producto: aplicado, cubierto por un conteo o anulado antes de aplicarse |
| `membership_plan_disciplines` | `V67` | Disciplinas que habilita cada plan: prioridad, cupo diario, horario y reparto (%) |
| `customer_subscription_schedules` | `V67` | Horario habitual del socio en cada contrato |
| `attendance_discipline_attributions` | `V67` | Ajustes manuales de la disciplina de un ingreso |
| `compensation_attribution_rules` | `V67` | Regla única por sucursal sobre cómo se cuentan los ingresos |
| `inventory_warehouses` | `V69` | Almacenes y mostradores por sucursal; `branch_stock`, `inventory_lots`, `kardex_movements` e `inventory_count_sessions` guardan `warehouse_id` |
| `counter_counts`, `counter_count_lines` | `V71` | Conteo del mostrador de cada turno: base al abrir, cantidades anotadas, esperado, diferencia y ajuste aplicado |
| `event_publication` | `V2` | Outbox transaccional de eventos Spring Modulith |
| `event_publication_archive` | `V2` | Histórico de eventos completados de Spring Modulith |

### E. Backoffice SaaS y Plataforma (9 tablas — `V17`–`V19`)
| Tabla | Migración Origen | Propósito Principal |
| :--- | :---: | :--- |
| `platform_admins` | `V17` (`V19`, `V22`) | Operadores y superadministradores de plataforma (`role`, `email` nullable único parcial) |
| `platform_refresh_tokens` | `V17` | Sesiones de plataforma con SHA-256 y cadena `replaced_by_id` |
| `platform_settings` | `V18` (`V22`) | Parámetros globales de storage y política de contraseñas (`updated_by`, `version`) |
| `subscription_plans` | `V19` (`V21`) | Catálogo de planes SaaS (`plan_category`, `duration_days >= 0`, límites base) |
| `tenant_subscriptions` | `V19` | Suscripción vigente `1:1` por tenant, gracia condicional, overrides y modo de suspensión |
| `subscription_charges` | `V19` | Cargos exigibles por ciclo (`PENDING`, `PARTIAL`, `PAID`, `WAIVED`, `due_date`) |
| `subscription_payments` | `V19` | Pagos registrados y conciliación FIFO |
| `tenant_daily_telemetry` | `V19` | Read-model CQRS de ventas y cancelaciones diarias por sucursal |
| `platform_audit_logs` | `V19` | Bitácora inmutable de plataforma (`details_json TEXT`) |

### F. Motor de Precios Condicionales y Reporting Agnóstico (3 tablas — `V28`–`V29`)
| Tabla | Migración Origen | Propósito Principal |
| :--- | :---: | :--- |
| `pricing_rules` | `V28` | Reglas condicionales de precios y promociones (`rule_type`, `conditions_json`, `discount_type`, `discount_value`, `auto_apply`, horarios/fechas vigencia) |
| `report_templates` | `V29` | Plantillas de reportes en HTML puro con `@page` (`paper_format`: `ROLL_58MM`/`ROLL_80MM`/`LETTER`, presets de sistema o personalizadas) |
| `report_template_assignments` | `V29` | Asignación jerárquica de plantillas por defecto por sucursal o tenant para `(module_code, report_type)` |

*(Conteo total verificado contra `backend/src/main/resources/db/migration/V*.sql`: esquema incremental `V1`–`V31`)*

---

## 3. Historial de Migraciones Flyway (`V1`–`V34`)

| Rango | Migraciones y Alcance |
| :--- | :--- |
| **`V1`–`V4`** | Esquema fundacional ERP (`V1`), outbox Spring Modulith (`V2`), slug y RBAC base (`V3`), combos/promociones/modificadores (`V4`) |
| **`V5`–`V8`** | Parametría sparse (`V5`), onboarding/NIT opcional (`V6`), matriz de permisos y `user_branches` (`V7`), `refresh_tokens` (`V8`) |
| **`V9`–`V12`** | Menús diarios e inventario flexible (`V9`), modalidades iniciales/consolidación (`V10`), modificadores en Kardex (`V11`), cancelaciones, PIN y autorizaciones (`V12`) |
| **`V13`–`V16`** | Delivery fee y `SCHEDULED_PICKUP` (`V13`), `dishes.image_url` (`V14`), `categories.code_prefix` (`V15`), `app_users.phone_number` (`V16`) |
| **`V17`–`V22`** | Plataforma Backoffice: `platform_admins` y tokens (`V17`), `platform_settings` (`V18`), suscripciones/pagos/telemetría/auditoría (`V19`), `app_users.last_login_at` (`V20`), categorías/ilimitados en planes (`V21`), email opcional y política de claves (`V22`) |
| **`V23`–`V24`** | Jornadas `branch_service_sessions`, combos `MENU_COURSE`, `daily_menu_combos` y `order_item_selections` (`V23`); ampliación `daily_menus.day_of_week VARCHAR(120)` (`V24`) |
| **`V25`–`V29`** | Branding dinámico de plataforma (`V25`), combos por categorías `combo_categories`, modificadores en combos `combo_modifier_groups` y `is_full_catalog` (`V26`), desacoplamiento inventario `inventory_items` y cargas masivas `inventory_batch_loads` (`V27`), precios condicionales `pricing_rules` y descuentos granulares en comanda (`V28`), motor de plantillas de impresión `report_templates` y asignaciones jerárquicas `report_template_assignments` (`V29`) |
| **`V30`–`V32`** | Identidad multi-rubro `tenants.business_vertical` default `'RESTAURANT'` (`V30`), progreso persistente de Guía Inicial por usuario y empresa `user_onboarding_progress` (`V31`), categoría `General` invariante, días predeterminados multi-día y N-menús compatibles por jornada (`V32`) |
| **`V33`–`V34`** | **`V33`** (`TASK-904`): 6 claves `security.rate_limit.*` en `platform_settings`. **`V34`** (`TASK-905`): tabla particionada mensualmente `tenant_audit_logs` (`PARTITION BY RANGE (created_at)`, PK `(id, created_at)`, índice `(tenant_id, created_at DESC)`, función `ensure_tenant_audit_log_partition(DATE)`, particiones mensuales iniciales + `DEFAULT`) |
| **`V35`–`V54`** | Gimnasio/Suscripciones, Accesos QR/RFID, Coaches legacy (`V43`), Pago Mixto (`V42`, `V45`), Reportería v2 (`V47`), Ciclo de vida/Soft Delete Oleadas 1–3 + Papelera (`V48`, `V50`–`V52`), App Launcher e iconos (`V49`, `V53`) y orden unificado POS + índice parcial combos (`V54`) |
| **`V55`** | **`PB-109`/`PB-110` (`ADR-0041`, `TASK-1056`):** Nuevas tablas `staff_members`, `disciplines`, `schedule_spaces`, `shift_templates`, `shift_occurrences`, `staff_compensation_policies`, `staff_settlement_batches` y `staff_settlement_items` con migración de `coaches`/`coach_commission_entries`, permisos `staff:*`/`scheduling:*`/`compensation:*` y programas `STAFF_MANAGEMENT` (`/staff`) + `SCHEDULING_CALENDAR` (`/scheduling`) |
| **`V56`–`V58`** | **`V56`** (`BUG-1018`): normalización de iconos de categorías a emoji Unicode. **`V57`** (`TASK-1033`, `ADR-0042`): motor de correo transaccional (`mail_provider_config`, `mail_templates`, `mail_messages`, `mail_delivery_attempts`) y retenciones `housekeeping.*`. **`V58`** (`TASK-1065`): columna opcional `address VARCHAR(255) NULL` en `customers` para ficha CRM multi-vertical |
| **`V68`–`V74`** | Supervisión de Ventas (`V68`), almacenes y mostradores (`V69`), política única al agotarse `inventory.stockout_policy` (`V70`) conteo del mostrador (`V71`) extracción de almacén (`V72`) y reposición: `replenishment_items`, `counter_replenishments` (`V73`) y mostrador propio del turno `cash_shifts.counter_id` (`V74`, `ADR-0045`) |
