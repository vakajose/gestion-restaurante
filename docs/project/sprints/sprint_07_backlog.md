---
title: "Sprint 7 Backlog — Catálogo Unificado, Combos por Categoría, Inventario Desacoplado, Precios Condicionales y Motor de Reportes"
category: "sprints"
sprint: 7
status: "completed"
last_updated: "2026-11-20"
---

# 🚀 Sprint 7 Backlog — Histórico de Tareas Completadas

> **Estado del Sprint:** `COMPLETADO Y CERTIFICADO (17/17 tareas finalizadas, Quality Gates 100% en verde)`  
> **Siguiente Ciclo Planificado:** [`sprint_08_planning.md`](./sprint_08_planning.md) (`TASK-801`–`TASK-806`)  
> **Documento Maestro de Planificación:** [`sprint_07_planning.md`](./sprint_07_planning.md)  
> ⬅️ **Navegación:** [Bóveda de Sprints (Histórico y Planificación)](./README.md) | [Product Backlog (Por Prioridades)](../product_backlog/README.md)  
> **Sprints Históricos:** [Sprint 1](./sprint_01_backlog.md) | [Sprint 2](./sprint_02_backlog.md) | [Sprint 3](./sprint_03_backlog.md) | [Sprint 4](./sprint_04_backlog.md) | [Sprint 5](./sprint_05_backlog.md) | [Sprint 6](./sprint_06_backlog.md)

---

## 📋 Resumen Ejecutivo del Sprint 7

El Sprint 7 abordó 17 tareas críticas y funcionales organizadas en 5 olas de implementación:
1. **Ola 1:** Corrección de bug de devolución remota (`TASK-701`), depuración del botón contextual POS (`TASK-702`), accesibilidad/contraste en modo oscuro de Backoffice (`TASK-703`), desacoplamiento de infraestructura OCI con Docker Compose (`TASK-704`), políticas IAM de ciclo de vida S3/Object Storage (`TASK-705`), parametrización dinámica de marca/branding (`TASK-706`) y acceso sin slug para usuarios finales con URLs parametrizadas y persistencia local (`TASK-707`).
2. **Ola 2:** Unificación del catálogo y combos dinámicos por categorías (`TASK-708`), creador embebido de combos con SKU auto-inferido (`TASK-709`), reestructuración de menús con precios/cupos específicos y proyección `FULL_CATALOG` (`TASK-710`), cableado de parámetros de pickup/delivery y Dexie v3 (`TASK-711`).
3. **Ola 3:** Desacoplamiento de `modules.inventory` mediante SPI `core.inventory.api.InventoryBridgePort` con auto-sincronización `Insumo ↔ Inventario` (`TASK-712`), carga masiva de stock con recálculo de costo promedio ponderado y bitácora de auditoría inmutable (`TASK-713`).
4. **Ola 4:** Motor de reglas de precios condicionales con notificaciones no invasivas (`TASK-714`), descuentos granulares por ítem/orden, precio libre con RBAC y visualización del costo base de almacén con advertencia de margen (`TASK-715`).
5. **Ola 5:** Motor agnóstico de reportería `modules.reporting` con presets HTML (`ROLL_58MM`, `ROLL_80MM`, `LETTER`), impresión silenciosa por `iframe` sin capturas de pantalla del DOM (`TASK-716`), desglose de "Resumen" vs "Ver detalle" en finanzas con reimpresión unificada (`TASK-717`).

---

## ✅ Tareas Completadas en Sprint 7

### 🌊 Ola 1 — Bugs Bloqueantes, Higiene UI, Infraestructura OCI y Acceso Transparente

- [x] **TASK-701 [BUG/CRÍTICA] [ERP - POS/FINANCE] (`PB-077`):**
  - *Problema resuelto:* Error `{amount=El monto es obligatorio}` al enviar devolución a cola remota.
  - *Entrega:* Inferencia automática de `amount` desde la venta/orden original en frontend y backend con validación de no nulidad.

- [x] **TASK-702 [UI/UX] [ERP - POS] (`PB-081`):**
  - *Problema resuelto:* Botón contextual de 3 puntos `•••` visible en POS incluso cuando no había opciones habilitadas.
  - *Entrega:* Condición `hasContextMenuOptions` para ocultar limpiamente el botón si no hay acciones aplicables.

- [x] **TASK-703 [UI/UX] [BACKOFFICE] (`PB-069`):**
  - *Problema resuelto:* Bajo contraste en modo oscuro en Backoffice (badges de métricas, loggers en caliente en `/platform/observability`).
  - *Entrega:* Clases Tailwind con contraste WCAG AA validado en modo oscuro y claro.

- [x] **TASK-704 [DEVOPS/INFRA] [OCI] (`PB-068`):**
  - *Problema resuelto:* Acoplamiento de `caddy` y `dozzle` en `docker-compose.prod.yml`.
  - *Entrega:* Separación en `docker/docker-compose.infra.yml` con red externa compartida `erp-infra-net`, permitiendo reiniciar la aplicación sin interrumpir el reverse proxy.

- [x] **TASK-705 [CLOUD/OPS] [OCI] (`PB-025` / ex `TASK-641`):**
  - *Problema resuelto:* Falta de política IAM y retención en bucket de backups.
  - *Entrega:* Regla de ciclo de vida `enable_bucket_lifecycle = true` (> 30 días) y política IAM para Object Storage en Terraform.

- [x] **TASK-706 [ARQ/FUNC] [BACKOFFICE/ERP] (`PB-003` / ex `TASK-642`):**
  - *Problema resuelto:* Branding estático "Tecton" cableado en código.
  - *Entrega:* Migración `V25__platform_branding_setting.sql`, endpoint público `GET /api/v1/public/platform/branding` y consumo dinámico de nombre/logo en Angular y React.

- [x] **TASK-707 [AUTH/UX] [CO-DISEÑO] (`PB-082`):**
  - *Problema resuelto:* Fricción al requerir que meseros/cajeros escriban el slug de la empresa.
  - *Entrega:* Ruta `/t/:slug`, persistencia en `localStorage`, login vinculado con nombre/logo comercial y enlace para cambiar de empresa manteniendo 100% retrocompatibilidad con `tenantIdentifier`.

---

### 🌊 Ola 2 — Núcleo de Catálogo, Combos Dinámicos, Menús y Offline

- [x] **TASK-708 [ARQ/FUNC] [ERP - CATÁLOGO/POS] [CO-DISEÑO] (`PB-061` / ex `TASK-637` y `TASK-638`):**
  - *Problema resuelto:* Combos atados a `CourseType` y menús desconectados de catálogo completo.
  - *Entrega:* Migración `V26__catalog_dynamic_combos_categories_and_full_menu.sql`, combos con bloques dinámicos por `category_id` (`0..*`), grupos de modificadores en combos y materialización de `FULL_CATALOG` con proyección en turno abierto.

- [x] **TASK-709 [BUG/UX] [ERP - CATÁLOGO] (`PB-078`):**
  - *Problema resuelto:* Notificaciones ocultas tras modales y edición de combos en modales anidados complejos.
  - *Entrega:* Notificaciones en `z-[9999]`, editor de combos embebido en la vista principal y generación secuencial automática del SKU por categoría.

- [x] **TASK-710 [FUNC/UX] [ERP - CATÁLOGO/POS] (`PB-079` + `PB-050`):**
  - *Problema resuelto:* Pestañas dispersas de catálogo y falta de precios/cupos diferenciados por menú.
  - *Entrega:* Pestaña unificada "Catálogo" con 6 secciones, soporte de precios y cupos por menú, sugerencia de menú por día de semana y duplicación rápida de menús.

- [x] **TASK-711 [ARQ/FUNC] [ERP - CONFIG/POS/DEXIE] (`PB-063` / ex `TASK-640`):**
  - *Problema resuelto:* Parámetros de negocio sin cablear en frontend y caché offline desactualizada.
  - *Entrega:* Configuración de timeout de inactividad, pickup/delivery fee, endpoint `PATCH /dishes/{id}/inventory-strategy`, y esquema Dexie v3 con soporte de menús y combos cacheados.

---

### 🌊 Ola 3 — Inventario Desacoplado y Carga Masiva en Lote

- [x] **TASK-712 [ARQ/FUNC] [ERP - INVENTARIO/KARDEX] [CO-DISEÑO] (`PB-071` / ex `TASK-636`):**
  - *Problema resuelto:* Acoplamiento entre el catálogo de restaurante y el motor de inventario.
  - *Entrega:* SPI `core.inventory.api.InventoryBridgePort`, tabla maestra `inventory_items`, auto-sincronización `Insumo -> Inventario` sin ciclos en Spring Modulith (`RestaurantModularityTests` pasando) y botón de vinculación con 1 clic.

- [x] **TASK-713 [FUNC] [ERP - INVENTARIO/COMPRAS] (`PB-070`):**
  - *Problema resuelto:* Carga manual individual por insumo que dificultaba el registro de facturas de compra.
  - *Entrega:* Endpoint `POST /api/v1/inventory/batch-loads`, recálculo de costo promedio ponderado, registro de movimiento `PURCHASE_IN` en Kardex y tabla de auditoría `inventory_batch_loads`.

---

### 🌊 Ola 4 — Motor de Precios Condicionales, Descuentos Granulares y Precio Libre

- [x] **TASK-714 [ARQ/FUNC] [ERP - POS/CATÁLOGO] [CO-DISEÑO] (`PB-073`):**
  - *Problema resuelto:* Ausencia de motor de promociones y descuentos automáticos/opcionales.
  - *Entrega:* Migración `V28__pricing_rules_and_order_granular_discounts.sql`, evaluación de reglas en la zona horaria de la sucursal, soporte de `PRODUCT_COMBINATION`, `QUANTITY_THRESHOLD` y `ORDER_SUBTOTAL_THRESHOLD`, notificaciones no invasivas en POS (`autoApply = true` chip verde, `autoApply = false` banner interactivo con [Aplicar] y [Omitir]).

- [x] **TASK-715 [FUNC/RBAC] [ERP - POS] (`PB-074`):**
  - *Problema resuelto:* Falta de soporte de descuentos manuales y precio libre para cajeros autorizados.
  - *Entrega:* Permiso `pos:price_override`, parámetro `pos.allow_manual_price_override`, validación RBAC estricta (HTTP 403), endpoint `GET /api/v1/pos/catalog-base-costs` para mostrar discretamente el costo base de almacén con alerta ámbar/roja si se digita un precio por debajo del costo base.

---

### 🌊 Ola 5 — Motor de Plantillas de Reportes en Texto y Finanzas

- [x] **TASK-716 [ARQ/BUG] [ERP - REPORTING/POS/FINANCE] [CO-DISEÑO] (`PB-075`):**
  - *Problema resuelto:* Impresión forzada en hoja carta y dependencia de capturas de pantalla del DOM para tickets.
  - *Entrega:* Migración `V29__reporting_templates_and_assignments.sql`, nuevo módulo independiente `modules.reporting`, 4 presets de sistema (`POS_RECEIPT_80MM_MINIMAL`, `POS_RECEIPT_58MM_MINIMAL`, `POS_RECEIPT_80MM_DETAILED`, `POS_RECEIPT_LETTER`), servicio frontend `ReportPrintService` con impresión silenciosa por `iframe` e interpolación segura anti-XSS.

- [x] **TASK-717 [UI/UX] [ERP - FINANZAS] (`PB-080`):**
  - *Problema resuelto:* Confusión entre modal de resumen y detalle analítico en el módulo de finanzas.
  - *Entrega:* Componente standalone `ShiftSalesDetailViewComponent` navegable dentro de `/finance` con botón "Volver a Finanzas", modal compacto para "Resumen" y reimpresión unificada usando `ReportPrintService`.

---

## 🔒 Certificación de Quality Gates

| Componente | Comando | Resultado | Estado |
| :--- | :--- | :--- | :--- |
| **Backend Unit & Integration** | `./mvnw test` | 257 tests run, 0 failures, 0 errors | ✅ **PASS** |
| **Spring Modulith ArchUnit** | `RestaurantModularityTests` | 3 tests run, 0 cycles, 0 boundary violations | ✅ **PASS** |
| **Flyway Discoverability** | `FlywayMigrationTest` | Migraciones `V1` a `V29` descubiertas y verificadas | ✅ **PASS** |
| **ERP Frontend Lint** | `npm run lint` | 0 linting errors | ✅ **PASS** |
| **ERP Frontend Tests** | `npm test -- --watch=false` | 49 test files, 475 tests passed, 0 failures | ✅ **PASS** |
| **ERP Frontend Build** | `npm run build` | Bundle generado satisfactoriamente | ✅ **PASS** |
| **Backoffice Frontend Lint** | `npm run lint` | 0 linting errors | ✅ **PASS** |
| **Backoffice Frontend Tests**| `npm test -- --run` | 12 test files, 26 tests passed, 0 failures | ✅ **PASS** |
| **Backoffice Frontend Build**| `npm run build` | Built in 2.32s | ✅ **PASS** |
| **DevSecOps Security Scan** | `run-security-scan.sh --quick`| 0 secrets leaked, non-root Dockerfiles | ✅ **PASS** |
