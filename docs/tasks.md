---
title: "Backlog Activo de Ejecución — Sprint 7"
category: "tasks"
sprint: 7
status: "completed"
tags:
  - tasks
  - sprint-backlog
  - sprint-7
  - execution
last_updated: "2026-11-20"
---

# 🚀 Backlog Activo — Sprint 7 (`TASK-701`–`TASK-717`)

> **Estado del Sprint:** `COMPLETADO Y CERTIFICADO (17/17 tareas finalizadas con Quality Gates 100% en verde)`  
> **Histórico de Tareas:** [`sprint_07_backlog.md`](./project/sprints/sprint_07_backlog.md)  
> **Documento Maestro de Planificación:** [`sprint_07_planning.md`](./project/sprints/sprint_07_planning.md)  
> **Siguiente Sprint Planificado:** [`sprint_08_planning.md`](./project/sprints/sprint_08_planning.md) (`TASK-801`–`TASK-806`)  
> **Histórico Cerrado (Sprints 1–6):** [`docs/project/sprints/README.md`](./project/sprints/README.md)  
> ⬅️ **Navegación:** [Product Backlog Vivo](./project/product_backlog/README.md) | [Bóveda de Pruebas](./testing/README.md)

---

## 📋 Reglas Operativas del Sprint 7

1. **Orden Estricto por Olas:** Respetar el grafo de dependencias de [`sprint_07_planning.md`](./project/sprints/sprint_07_planning.md) (`Ola 1` $\rightarrow$ `Ola 2` $\rightarrow$ `Ola 3` $\rightarrow$ `Ola 4` / `Ola 5`).
2. **Flyway Secuencial (`V25`–`V29`):** Migraciones implementadas: `V25` (Platform Branding), `V26` (Dynamic Combos & Menus), `V27` (Decoupled Inventory Items & Batch Loads), `V28` (Pricing Rules & Granular Discounts), `V29` (Reporting Templates & Assignments).
3. **Pruebas Inteligentes y de Alto Valor:** Cobertura focalizada en invariantes críticas de negocio, aislamiento multi-tenant, concurrencia, `RestaurantModularityTests` y regresiones reales.
4. **Quality Gates:** `./mvnw test` (257 pruebas pasando, 0 fallos), `npm run lint && npm test -- --watch=false && npm run build` (ERP: 475 pruebas pasando), `npm run lint && npm test -- --run && npm run build` (Backoffice: 26 pruebas pasando), `./scripts/security/run-security-scan.sh --quick` (0 leaks, 0 vulnerabilidades). Prohibido `git push` autónomo.

---

## 🌊 Ola 1 — Bugs Bloqueantes, Higiene UI, Infraestructura OCI y Acceso Transparente

- [x] **TASK-701 [BUG/CRÍTICA] [ERP - POS/FINANCE] (`PB-077`):** Corregir error `{amount=El monto es obligatorio}` al enviar devolución a cola remota, extrayendo el importe automáticamente desde la orden/venta original y validando consistencia en frontend y backend.
- [x] **TASK-702 [UI/UX] [ERP - POS] (`PB-081`):** Auditar y eliminar (o cablear si aplica) el botón contextual vacío *"Opciones del turno"* (3 puntos) en la pantalla POS cuando no existan opciones disponibles.
- [x] **TASK-703 [UI/UX] [BACKOFFICE] (`PB-069`):** Corregir contraste en modo oscuro en `backoffice-frontend/` (badges de métricas, loggers en caliente en `/platform/observability` y botones de navegación).
- [x] **TASK-704 [DEVOPS/INFRA] [OCI] (`PB-068`):** Extraer `caddy` y `dozzle` a `docker/docker-compose.infra.yml` independiente (red externa compartida) dejando `docker/docker-compose.prod.yml` solo con servicios de aplicación, y actualizar runbooks/workflows.
- [x] **TASK-705 [CLOUD/OPS] [OCI] (`PB-025` / ex `TASK-641`):** Agregar política IAM de Object Storage y activar `enable_bucket_lifecycle = true` (`> 30 días`) en [`infra/oci/terraform/storage.tf`](../infra/oci/terraform/storage.tf) para `erp-db-backups`.
- [x] **TASK-706 [ARQ/FUNC] [BACKOFFICE/ERP] (`PB-003` / ex `TASK-642`):** Parametrizar título y branding dinámico de la plataforma (`Tecton` por defecto) en `platform_settings` y consumirlo dinámicamente en `frontend/` y `backoffice-frontend/`.
- [x] **TASK-707 [AUTH/UX] [CO-DISEÑO] (`PB-082`):** Implementar acceso transparente sin fricción de `tenant_slug` para usuarios finales de restaurantes/negocios, manteniendo 100% de retrocompatibilidad con `tenantIdentifier` en `POST /api/v1/auth/login`.

---

## 🌊 Ola 2 — Núcleo de Catálogo, Combos Dinámicos, Menús y Offline

- [x] **TASK-708 [ARQ/FUNC] [ERP - CATÁLOGO/POS] [CO-DISEÑO] (`PB-061` / ex `TASK-637` y `TASK-638`):** Unificar base vendible del catálogo, reemplazar `CourseType` (*Tiempos del Menú*) por categorías reales (`category_id`, cardinalidad `0..*`) en combos dinámicos, habilitar `ModifierGroup` en combos y materializar `FULL_CATALOG` como menú por defecto (con regla de auto-agregado en turno abierto solo cuando está activa *Carta Completa*).
- [x] **TASK-709 [BUG/UX] [ERP - CATÁLOGO] (`PB-078`):** Corregir visibilidad de notificaciones/errores sobre modales (`z-[9999]`), convertir el creador/editor de combos en vista embebida en pantalla (`z-index` base, sin modal complejo) e inferir automáticamente el código secuencial al seleccionar categoría.
- [x] **TASK-710 [FUNC/UX] [ERP - CATÁLOGO/POS] (`PB-079` + `PB-050`):** Reestructurar **Catálogo** (`Platos` con recetas, `Menús`, `Categorías`, `Combos`, `Complementos`, `Insumos` desacoplando Inventario/Kardex); soportar precios y cupos por menú, menú sugerido por defecto por día de semana (máx. 1/día), duplicación y creación rápida de menú desde apertura de sesión/turno.
- [x] **TASK-711 [ARQ/FUNC] [ERP - CONFIG/POS/DEXIE] (`PB-063` / ex `TASK-640`):** Cablear `security.session_inactivity_timeout_minutes`, `pos.allow_scheduled_pickup`, `pos.delivery_fee_enabled` y `pos.delivery_fee_default`; exponer selector UI + `PATCH` de `InventoryStrategy`; actualizar caché offline Dexie (`LocalCatalogRepository` / `appDb`) sobre el nuevo modelo de Combos y Menús.

---

## 🌊 Ola 3 — Inventario Desacoplado y Carga Masiva en Lote

- [x] **TASK-712 [ARQ/FUNC] [ERP - INVENTARIO/KARDEX] [CO-DISEÑO] (`PB-071` / ex `TASK-636`):** Rediseñar y desacoplar completamente `modules.inventory` del POS de restaurante (agnóstico al rubro, insumos crudos vs pre-elaborados, Kardex formal) y construir el puente/sincronización opcional `Insumos ↔ Stock` sin doble carga manual.
- [x] **TASK-713 [FUNC] [ERP - INVENTARIO/COMPRAS] (`PB-070`):** Implementar carga múltiple/en lote de stock desde facturas o notas de compra (asociando códigos existentes, cantidades y costos totales/unitarios) con actualización de costo unitario base y bitácora inmutable de cargas.

---

## 🌊 Ola 4 — Motor de Precios Condicionales, Descuentos Granulares y Precio Libre

- [x] **TASK-714 [ARQ/FUNC] [ERP - POS/CATÁLOGO] [CO-DISEÑO] (`PB-073`):** Implementar motor de reglas de precios condicionales por combinación específica de productos (cantidad, monto acumulado, horario, rango de fechas, activación auto/manual) y descuentos granulares (fijos / %) por ítem individual y sobre el total en la nota de venta (`orders`/`order_items`/Dexie).
- [x] **TASK-715 [FUNC/RBAC] [ERP - POS] (`PB-074`):** Habilitar reasignación libre de precios y descuentos manuales por cajero autorizado (vía RBAC y/o configuración empresa/sucursal), mostrando el precio base/costo de almacén cuando el ítem esté vinculado a inventario para evaluar margen en venta.

---

## 🌊 Ola 5 — Motor de Plantillas de Reportes en Texto y Finanzas

- [x] **TASK-716 [ARQ/BUG] [ERP - REPORTING/POS/FINANCE] [CO-DISEÑO] (`PB-075`):** Corregir impresión forzada en hoja carta $\rightarrow$ formato rollo térmico; implementar motor declarativo de plantillas de reportes en texto (**sin captura de pantalla DOM**) con diseños seleccionables (incluyendo ticket minimalista) y reimpresión unificada desde Finanzas con plantilla por defecto o selector de formato.
- [x] **TASK-717 [UI/UX] [ERP - FINANZAS] (`PB-080`):** Extraer componente analítico reutilizable de ventas del día/turno para que *"Resumen"* muestre una síntesis real en modal responsivo y *"Ver detalle"* abra la vista completa navegable en `/finance` con retorno fluido.
