---
title: "Product Backlog Vivo: Prioridad P1 (Alta Prioridad)"
category: "product-backlog"
priority: "P1"
tags:
  - backlog
  - p1
  - high-priority
  - operations
  - sprint-7
  - sprint-8
last_updated: "2026-11-25"
status: "active"
---

# 🟠 Product Backlog Vivo — Prioridad P1 (Alta Prioridad)

> [!NOTE]
> **Definición de Prioridad P1:** Funcionalidades críticas para la operación cotidiana, desacoplamiento arquitectónico, estabilización UAT y madurez del producto.  
> **Histórico Archivado:** Los ítems P1 completados en Sprints 2–6 (`PB-011`, `PB-012`, `PB-016`, `PB-020`, `PB-025` base, `PB-027`–`PB-032`, `PB-034`, `PB-035`, `PB-037`, `PB-039`, `PB-042`–`PB-044`, `PB-046`, `PB-047`, `PB-057`, `PB-058` base, `PB-060`) residen cerrados en [`docs/project/sprints/README.md`](../sprints/README.md).  
> ⬅️ **Navegación:** [Índice General del Backlog](./README.md) | [Prioridad P0](./00_prioridad_p0_critica.md) | [Prioridad P2](./02_prioridad_p2_media.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Ítems P1 Pendientes

| Identificador | Título | Categoría | Estado / Sprint | Tareas Asociadas |
| :--- | :--- | :--- | :--- | :--- |
| **PB-077** | Bug: Error `{amount=El monto es obligatorio}` en Devolución / Envío a Cola Remota en POS | POS & Devoluciones (`BUG`) | Sprint 7 (Ola 1) | `TASK-701` |
| **PB-061** | Unificación de Catálogo, Categorías Reales en Combos Dinámicos (`0..*`) y Materialización `FULL_CATALOG` | Catálogo & POS / Arquitectura | Sprint 7 (Ola 2) | `TASK-708` *(ex `637`/`638`)* |
| **PB-078** | Bug/UX: Notificaciones Ocultas en Modal de Combo, Formulario Embebido e Inferencia de Código | Catálogo & UI/UX (`BUG`) | Sprint 7 (Ola 2) | `TASK-709` |
| **PB-079** | Reestructuración de Catálogo (`Platos`, `Menús`, `Insumos`), Menús por Día y Creación en Apertura | Catálogo & Turnos POS | Sprint 7 (Ola 2) | `TASK-710` |
| **PB-063** | Completar Cableado de Parámetros Declarados, Selector `InventoryStrategy` y Caché Offline Combos/Menús | Config, POS, Catálogo & Dexie | Sprint 7 (Ola 2) | `TASK-711` *(ex `TASK-640`)* |
| **PB-071** | Rediseño y Desacoplamiento Total del Módulo de Inventario (Agnóstico al Rubro) y Sync Insumos ↔ Stock | Inventario & Arquitectura | Sprint 7 (Ola 3) | `TASK-712` *(ex `TASK-636`)* |
| **PB-070** | Carga Múltiple/En Lote de Stock desde Facturas o Notas de Compra y Bitácora de Cargas | Inventario & Abastecimiento | Sprint 7 (Ola 3) | `TASK-713` |
| **PB-073** | Motor de Precios Condicionales por Combinación y Descuentos Granulares (Ítem / Total) en Nota de Venta | Motor de Precios & POS | Sprint 7 (Ola 4) | `TASK-714` |
| **PB-074** | Reasignación Libre de Precios por Cajero Autorizado (RBAC/Config) y Visibilidad de Precio Base | POS, RBAC & Margen | Sprint 7 (Ola 4) | `TASK-715` |
| **PB-075** | Motor de Plantillas de Reportes en Texto, Comprobantes Térmicos Minimalistas y Reimpresión en Finanzas | Reportería, POS & Finanzas | Sprint 7 (Ola 5) | `TASK-716` |
| **PB-072** | Arquitectura Base Multi-Rubro (`VerticalProfile`), Desacoplamiento `Inventory ↔ Catalog` y Menú 2 Niveles | Plataforma, Onboarding, Inventario & Nav | Sprint 8 (Ola 1) | `TASK-801` |
| **PB-083** | Rediseño Split-Screen Unificado de Onboarding (3 Pasos) y Login con Detección de Slug | Auth, Onboarding & UI/UX | Sprint 8 (Ola 1) | `TASK-807` |
| **PB-049** | Guía Inicial Interactiva en Side Panel (`Paso 0` `/t/:slug`) + Spotlight Visual en Pantalla (`driver.js`) | Onboarding & UX | Sprint 8 (Ola 3) | `TASK-804` |
| **PB-062** | Wiki / Manual Web Integrado en la Aplicación para Usuario Final | Documentación In-App / UX | Sprint 8 | `TASK-805` *(ex `TASK-639`)* |
| **PB-021** | Inicialización de Stock, Recepción de Compras, Lotes y Mermas | Inventario & Kardex | Parcial *(Evoluciona en `PB-070`/`PB-071`)* | `TASK-712`, `TASK-713` |
| **PB-004** | Transferencias de Insumos entre Sucursales (`StockTransfer`) | Inventario Multi-Sucursal | En Backlog | Por Planificar |
| **PB-033** | Modelo de Inventario Parametrizable (Almacén General vs Sucursal) | Inventario & Arquitectura | En Backlog | Por Planificar |
| **PB-005** | Consolidación Financiera y Reportería Multi-Sucursal | Finanzas / BI | En Backlog | Por Planificar |
| **PB-024** | Panel de Analítica, Métricas de Negocio y Rentabilidad Neta | BI / Analítica Financiera | En Backlog (Candidato Sprint 9) | Por Planificar |
| **PB-085** | Hardening `@Version` (`409`), IP Confiable (`X-Forwarded-For`), Headers HTTP y Auditoría AOP | Core, Seguridad & Arquitectura | Completado Sprint 9A | `TASK-901` ✅ |
| **PB-086** | Caché Selectivo Multi-Tenant (`Spring Cache + Caffeine`) y Optimización `existsBy`/`getReferenceById` | Core, Catálogo & Performance | Completado Sprint 9A | `TASK-902` ✅ |
| **PB-087** | Sesión Segura (`HttpOnly` Cookie + RAM) Compatible con POS Offline y Futuro Kiosko `GYM` | Auth, Seguridad & UX | Completado Sprint 9A | `TASK-903` ✅ |
| **PB-088** | Rate Limiting Adaptativo en Auth/Onboarding Parametrizable en Backoffice (`platform_settings`) | Seguridad & Backoffice | Completado Sprint 9A | `TASK-904` ✅ |
| **PB-089** | Módulo `core.audit` Orientado a Eventos No Bloqueante y Tabla Particionable (`tenant_audit_logs`) | Auditoría, Core & BD | Completado Sprint 9A | `TASK-905` ✅ |

---

## Detalle Exhaustivo de Requerimientos P1 Pendientes

<a id="pb-004"></a>
### PB-004 [INVENTORY] [NEGOCIO]: Transferencias de Insumos entre Sucursales (`StockTransfer`)
- **Categoría:** Inventario Multi-Sucursal
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog (Post-Desacoplamiento PB-071)`
- **Alcance:** Solicitud, despacho y confirmación de recepción de insumos entre sucursales de un mismo inquilino, con control de stock en tránsito y movimientos Kardex correlacionados.

---

<a id="pb-005"></a>
### PB-005 [FINANCE] [BI]: Consolidación Financiera y Reportería Multi-Sucursal
- **Categoría:** Finanzas / BI
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog`
- **Alcance:** Vista ejecutiva consolidada para el propietario con múltiples locales: rentabilidad neta agregada, comparativas de ventas entre sucursales y análisis consolidado de gastos y mermas.

---

<a id="pb-021"></a>
### PB-021 [INVENTORY] [NEGOCIO]: Inicialización de Stock, Recepción de Compras, Lotes y Mermas
- **Categoría:** Inventario & Kardex / Ciclo de Abastecimiento
- **Prioridad:** `P1 - Alta`
- **Estado:** `Parcial (Base en TASK-206 y TASK-635; evolución absorbida en PB-070 / PB-071 — Sprint 7)`
- **Alcance:** Evolución hacia recepción de compras en lote (`PB-070`), insumos pre-elaborados, desacoplamiento de inventario y flujo completo de mermas (`PB-071`).

---

<a id="pb-024"></a>
### PB-024 [FINANCE] [BI]: Panel de Analítica, Métricas de Negocio y Rentabilidad Neta
- **Categoría:** Business Intelligence / Analítica Financiera
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog (Pospuesto formalmente hasta consolidar ciclo de abastecimiento PB-070/PB-071)`
- **Alcance:** Utilidad neta real (Ventas POS - Costo Kardex - Gastos Operativos), ticket promedio, ranking de platos y filtros multi-sucursal aislados por RBAC.

---

<a id="pb-033"></a>
### PB-033 [INVENTORY] [ARQUITECTURA]: Modelo de Inventario Parametrizable (Almacén General Centralizado vs Directo por Sucursal)
- **Categoría:** Inventario & Arquitectura Multi-Sucursal
- **Prioridad:** `P1 - Alta`
- **Estado:** `En Backlog (Post-Desacoplamiento PB-071)`
- **Alcance:** Parámetro `INVENTORY_DISTRIBUTION_MODEL` (`DIRECT_PER_BRANCH` vs `CENTRAL_WAREHOUSE_HUB`) articulado con transferencias internas (`PB-004`).

---

<a id="pb-049"></a>
### PB-049 [ONBOARDING] [UX]: Rediseño Arquitectónico y UX de Cero del Tutorial y Guía Inicial Interactiva en Side Panel + Spotlight (`driver.js`)
- **Categoría:** Experiencia de Usuario & Onboarding / Activación de Primeros Clientes
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Completado en Sprint 8 — Ola 3 (TASK-804)`
- **Alcance Funcional y Técnico:**
  - **Botón renovado y visible de Tutorial / Guía Inicial** que despliega un **Side Panel persistente** (persistencia backend por tenant/usuario en `V31` + fallback offline `localStorage`) con checklist interactivo adaptado a la plantilla del rubro:
    0. **Paso 0 — Acceso Rápido:** Mostrar y copiar enlace `/t/:slug` e instrucciones para guardar acceso directo en escritorio o móvil.
    1. **Hito A — Catálogo:** Categorías, Platos/Productos, Combos, Complementos/Extras, Menús y Jornadas.
    2. **Hito B — Punto de Venta (`POS`):** Verificación previa de catálogo, Apertura de turno y caja, Venta del primer producto, Gastos, Devoluciones y Cierre de caja.
    3. **Hito C — Control de Caja (`/cash-control`).**
    4. **Hito D — Finanzas y Arqueos (`/finance`).**
  - **Modo Híbrido Side Panel + Spotlight Visual (`driver.js`):** Cada hito ofrece botón *"Mostrarme en pantalla"* que navega si es necesario, pliega el Side Panel en móvil, oscurece el fondo resaltando paso a paso los componentes reales en pantalla y permite volver en cualquier momento a *"Quitar guía visual / Solo leer"*.
- **Criterios de Aceptación:**
  - El usuario puede pausar, retomar, minimizar o completar el checklist entre rutas sin perder estado ni bloquear la UI móvil/escritorio.

---

<a id="pb-061"></a>
### PB-061 [CATALOG/POS] [ARQUITECTURA]: Unificación de Catálogo, Categorías Reales en Combos Dinámicos (`0..*`) y Materialización `FULL_CATALOG`
- **Categoría:** Catálogo & POS / Arquitectura Conceptual
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 2 (TASK-708; absorbe TASK-637 y TASK-638)`
- **Contexto:** Los combos dinámicos actuales usan `CourseType` (*Tiempo del Menú del Día*) en lugar de categorías reales del catálogo, provocando fallos de selección en el POS. Además, `FULL_CATALOG` no está materializado como menú por defecto.
- **Alcance Funcional y Técnico:**
  1. **Reemplazo de `CourseType` por Categorías Reales:** Cada bloque dinámico de combo apunta directamente a categorías existentes del catálogo (`category_id`) con cardinalidad libre `0..*` (`min`/`max`).
  2. **Unificación de Elementos Vendibles y Complementos en Combos:** Generalizar atributos base de elementos del catálogo (platos, combos, complementos) y habilitar `ModifierGroup` en combos con recargos por selecciones `0..*`.
  3. **Materialización de `FULL_CATALOG` y Regla en Turno Abierto:** Si la sesión activa opera con el menú por defecto *Carta Completa*, todo nuevo elemento creado se incorpora automáticamente al POS; si opera con un **menú específico distinto**, el nuevo elemento **NO** se agrega automáticamente salvo asignación explícita.
- **Criterios de Aceptación:**
  - En el creador de combos solo se listan categorías existentes y el POS resuelve ítems disponibles tanto en `FULL_CATALOG` como en menús específicos.

---

<a id="pb-062"></a>
### PB-062 [DOCS/UX] [ERP/BACKOFFICE]: Wiki / Manual Web Integrado en la Aplicación para Usuario Final
- **Categoría:** Documentación In-App / Experiencia de Usuario
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado en Sprint 8 — Ola 3 (TASK-805; ex TASK-639)`
- **Alcance Funcional y Técnico:**
  - Evaluar librerías Markdown ligeras frente a implementación propia (peso en bundle y mantenimiento) y exponer manual navegable contextualizado por módulo y rol dentro de la aplicación.

---

<a id="pb-063"></a>
### PB-063 [CONFIG/POS/CATALOG/DEXIE] [ARQUITECTURA]: Completar Cableado de Parámetros Declarados, Selector `InventoryStrategy` y Caché Offline Dexie para Combos/Menús
- **Categoría:** Configuración, POS, Catálogo & Offline-First
- **Prioridad:** `P1 - Alta`
- **Estado:** `Planificado en Sprint 7 — Ola 2 (TASK-711; ex TASK-640)`
- **Alcance Funcional y Técnico:**
  1. Conectar `security.session_inactivity_timeout_minutes` a `IdleTimerService`.
  2. Cablear `pos.allow_scheduled_pickup`, `pos.delivery_fee_enabled` y `pos.delivery_fee_default` en POS UI/backend.
  3. Exponer `PATCH /api/v1/catalog/dishes/{id}/inventory-strategy` y selector UI en `/catalog`.
  4. Extender `LocalCatalogRepository` / `appDb` (Dexie) para cachear y operar offline con el nuevo modelo de Combos y Menús.

---

<a id="pb-070"></a>
### PB-070 [INVENTORY] [NEGOCIO]: Carga Múltiple / En Lote de Stock desde Facturas o Notas de Compra y Bitácora de Cargas
- **Categoría:** Inventario & Abastecimiento / Compras
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 3 (TASK-713; Origen: OBS-025)`
- **Alcance Funcional y Técnico:**
  - Registro atómico de carga múltiple de $N$ productos/insumos desde una factura o nota de compra (sin requerir aún módulo completo de proveedores), asociando por código existente cantidad y precio, actualizando costos base unitarios y registrando una **bitácora inmutable de cargas**.

---

<a id="pb-071"></a>
### PB-071 [INVENTORY/ARQ] [ARQUITECTURA]: Rediseño y Desacoplamiento Total del Módulo de Inventario (Agnóstico al Rubro) y Sincronización Insumos ↔ Stock
- **Categoría:** Inventario, Kardex & Arquitectura Spring Modulith
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 3 (TASK-712; absorbe TASK-636, OBS-026 y Punto 11)`
- **Alcance Funcional y Técnico:**
  1. Rediseñar `modules.inventory` de forma 100% agnóstica al giro del negocio (ítems de almacén, lotes, pre-elaborados, Kardex y costos base) sin dependencias hacia detalles internos del POS de restaurante.
  2. Relación desacoplada vía contratos públicos `.api`/eventos entre `Insumos` (Catálogo) y `Stock` (Inventario).
  3. Sincronización opcional sin doble carga: permitir insumos libres sin inventario, y cuando la integración esté habilitada proveer carga/sincronización automática entre ambos.

---

<a id="pb-072"></a>
### PB-072 [GLOBAL/POS] [ARQUITECTURA]: Arquitectura Base Multi-Rubro (`VerticalProfile`), Desacoplamiento `Inventory ↔ Catalog` y Menú Lateral Declarativo
- **Categoría:** Plataforma, Inventario, Navegación UX & Especialización de Negocio
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Completado en Sprint 8 — Ola 1 (TASK-801; Origen: OBS-027)`
- **Alcance Funcional y Técnico:**
  1. Modelo `BusinessVertical` y `VerticalProfile` en `tenants` (`V30`), con **`RESTAURANT` como única vertical productiva activa** y `RETAIL` / `GYM` catalogadas como `COMING_SOON` (`enabled = false`) sin implementar aún sus flujos operativos específicos.
  2. Cierre de inversión de dependencias `modules.inventory ↔ modules.catalog` mediante `ConsumptionResolverPort` en `core.inventory.api` (eliminando `CatalogPublicApi` y DTOs de restaurante dentro de `KardexService`).
  3. Menú lateral declarativo de hasta **2 niveles** en `NavigationRegistryService` (RBAC + `VerticalProfile`) con acordeón en escritorio, popover en Mini-Rail (`76px`) y navegación directa a sub-secciones de Catálogo e Inventario.
  4. Siembra de menú diario de ejemplo (`DailyMenu`) en las plantillas de Restaurante (`FAST_FOOD`, `TRADITIONAL`, `CAFE`) manteniendo `EMPTY` limpia.

---

<a id="pb-083"></a>
### PB-083 [AUTH/ONBOARDING] [UX]: Rediseño Split-Screen Unificado de Onboarding (3 Pasos) y Login con Detección de Slug
- **Categoría:** Autenticación, Alta Rápida & Experiencia de Usuario
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Completado en Sprint 8 — Ola 1 (TASK-807)`
- **Alcance Funcional y Técnico:**
  1. Layout Split-Screen compartido (`AuthShellComponent`) adaptado a temas Claro/Oscuro: imagen atmosférica generada al lado izquierdo con degradado izquierda $\rightarrow$ derecha hacia superficie plana al lado derecho; marca dinámica (`Tecton`), título, invitación e indicador de pasos a la izquierda y formulario amplio a la derecha.
  2. Enrutamiento inteligente en entrada raíz: si hay slug en URL (`/t/:slug`, `?empresa=`) o `localStorage` $\rightarrow$ `/auth/login`; sin slug $\rightarrow$ `/onboarding` (con transición animada entre ambos).
  3. Onboarding simplificado en 3 pasos animados:
     - **Paso 1:** Nombre de empresa, Slug auto-inferido en label estilizado con botón para editar y ayuda *"¿Qué es esto?"*, Usuario y Contraseña (validando confirmación de contraseña en modal discreto animado al pulsar *Siguiente*). En backend: `branch`, `fullName` y `email` pasan a ser opcionales/inferidos.
     - **Paso 2:** Selector de rubro en tarjetas largas translúcidas (*Restaurante* habilitado; *Tienda / Retail* y *Gym* marcados *Próximamente*).
     - **Paso 3:** Plantillas del rubro (3 de Restaurante + *Vacía*, sin checkbox redundante de catálogo demo) $\rightarrow$ modal resumen animado $\rightarrow$ mini carga $\rightarrow$ bienvenida $\rightarrow$ `/pos`.
  4. Login unificado con la misma estética: muestra nombre comercial cuando detecta slug (o input editable en dispositivo nuevo) y CTA destacado *"¿Eres nuevo? Registra tu Empresa Gratis"*.

---

<a id="pb-073"></a>
### PB-073 [POS/CATALOG] [NEGOCIO]: Motor de Precios Condicionales por Combinación de Productos y Descuentos Granulares (Ítem y Total) en Nota de Venta
- **Categoría:** Motor de Precios, Promociones & POS
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 4 (TASK-714; Origen: OBS-029)`
- **Alcance Funcional y Técnico:**
  1. Reglas condicionales por combinación específica de productos (cantidad, monto acumulado, horario, rango de fechas, activación automática o manual).
  2. Descuentos granulares en `orders` y `order_items` tanto **por ítem individual** como **sobre el total del pedido** (monto fijo o porcentual), reflejados en ticket, arqueo y sincronización offline.

---

<a id="pb-074"></a>
### PB-074 [POS/RBAC] [NEGOCIO]: Reasignación Libre de Precios en POS por Cajero Autorizado (RBAC/Config) y Visibilidad de Precio Base de Almacén
- **Categoría:** POS, Seguridad RBAC, Parametría & Control de Margen
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 4 (TASK-715; Origen: OBS-030)`
- **Alcance Funcional y Técnico:**
  1. Permisos RBAC y/o configuración empresa/sucursal para habilitar edición libre de precio final y descuentos manuales en comanda con trazabilidad auditada.
  2. Visualización del **precio base / costo de almacén** (proveniente de las cargas `PB-070`/`PB-071`) al operador autorizado para evaluar margen al momento de la venta.

---

<a id="pb-075"></a>
### PB-075 [REPORTING/POS/FINANCE] [ARQ/BUG]: Motor de Plantillas de Reportes en Texto, Comprobantes Térmicos Minimalistas y Reimpresión en Finanzas
- **Categoría:** Impresión, Reportería & POS / Finanzas
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 5 (TASK-716; Origen: Puntos 1–4)`
- **Alcance Funcional y Técnico:**
  1. Corregir impresión forzada en hoja carta $\rightarrow$ formato rollo térmico.
  2. Motor declarativo de plantillas de reportes en **texto** (sin captura de pantalla DOM), reutilizable en cualquier módulo.
  3. Múltiples diseños configurables por empresa (incluyendo **comprobante minimalista** de ahorro de papel y variantes detalladas).
  4. Reimpresión desde Finanzas invocando la plantilla por defecto o permitiendo elegir formato alternativo.

---

<a id="pb-077"></a>
### PB-077 [POS/FINANCE] [BUG]: Corrección de Error de Validación `{amount=El monto es obligatorio}` en Devolución / Envío a Cola Remota
- **Categoría:** POS & Devoluciones / Estabilización
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `CRÍTICA`
- **Estado:** `Planificado en Sprint 7 — Ola 1 (TASK-701; Origen: Punto 7)`
- **Alcance Funcional y Técnico:**
  - Extraer/derivar automáticamente `amount` desde la venta/orden original al enviar una solicitud de devolución a la cola remota en frontend y validar consistencia en backend, con prueba de regresión.

---

<a id="pb-078"></a>
### PB-078 [CATALOG/UI-UX] [BUG/MEJORA]: Notificaciones Ocultas en Modal de Combo, Formulario Embebido en Pantalla e Inferencia de Código por Categoría
- **Categoría:** Catálogo & UI/UX / Estabilización
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 2 (TASK-709; Origen: Punto 8)`
- **Alcance Funcional y Técnico:**
  1. Emitir errores siempre visibles (`<app-toast-portal>` en `z-[9999]` o alerta inline visible).
  2. Convertir el creador/editor de combos en componente embebido en pantalla (`z-index` base, sin modal complejo).
  3. Auto-inferir el código secuencial del combo al seleccionar su categoría.

---

<a id="pb-079"></a>
### PB-079 [CATALOG/POS] [NEGOCIO/UX]: Reestructuración de Catálogo (`Platos`, `Menús`, `Insumos`), Menús por Defecto por Día de Semana, Cupos/Precios y Creación en Apertura
- **Categoría:** Catálogo & Apertura de Sesiones POS
- **Prioridad:** `P1 - Alta`
- **Criticidad:** `ALTA`
- **Estado:** `Planificado en Sprint 7 — Ola 2 (TASK-710; Origen: Puntos 10 y 11; consolida PB-050)`
- **Alcance Funcional y Técnico:**
  1. Renombrar sección principal a **Catálogo** (separando Inventario/Kardex) con pestañas: **Platos** (mantiene edición de recetas), **Menús**, **Categorías**, **Combos**, **Complementos** e **Insumos**.
  2. Menús como plantillas de jornada con **cupo y precio específico opcional por menú**, y **menú sugerido por defecto por día de semana** (máx. 1 por día, opcional, no restrictivo).
  3. Acceso directo para crear o duplicar menú desde la pantalla de apertura de sesión/turno.

---

<a id="pb-085"></a>
### PB-085 [CORE/SEC/ARQ] [HARDENING]: Mapeo `@Version` (`409 Conflict`), IP Confiable (`X-Forwarded-For`), Headers HTTP y Auditoría AOP
- **Categoría:** Core, Seguridad & Salud Arquitectónica
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado en Sprint 9A (TASK-901)`
- **Alcance Funcional y Técnico:**
  1. Capturar `OptimisticLockingFailureException` / `ObjectOptimisticLockingFailureException` en `GlobalExceptionHandler` devolviendo `409 Conflict` (`CONCURRENT_MODIFICATION`, RFC 7807) en lugar de `500`.
  2. Reemplazar el parsing manual de `X-Forwarded-For.split(",")[0]` en `AuthController` y `PlatformAuditService` delegando en `server.forward-headers-strategy: framework` (`request.getRemoteAddr()` desde proxies confiables).
  3. Corregir la pérdida de headers de seguridad (`X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`) en Nginx/Caddy cuando `location` define `Cache-Control`, **sin** añadir restricciones `Permissions-Policy` sobre cámara o hardware biométrico/USB (necesarios para el futuro módulo `GYM`).
  4. Ejecutar auditoría preventiva de *self-invocation* AOP (`@Transactional`, `@Async`, `@Cacheable`) y análisis pragmático de complejidad real en servicios extensos (`CatalogServiceImpl`, `DailyMenuServiceImpl`) para extraer dominio puro solo donde exista retorno real.

---

<a id="pb-086"></a>
### PB-086 [CORE/CATALOG/PERF] [RENDIMIENTO]: Caché Selectivo Multi-Tenant (`Spring Cache + Caffeine`) y Optimización `existsBy`/`getReferenceById`
- **Categoría:** Core, Catálogo & Optimización de BD
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado en Sprint 9A (TASK-902 — ADR-0034)`
- **Alcance Funcional y Técnico:**
  1. Incorporar `spring-boot-starter-cache` + **Caffeine** (W-TinyLFU, `maximumSize`, TTL corto y `recordStats()` para métricas Micrometer), reemplazando los 3 `ConcurrentHashMap` sin cota (`ParameterCacheService`, `PlatformSettingsServiceImpl`, `TenantEntitlementServiceImpl`).
  2. Cachear rutas calientes multi-tenant con clave obligatoria por `tenantId`/`branchId` y `sync = true` donde aplique: validación de sucursal en `JwtAuthenticationFilter`, `TenantConfigServiceImpl`/`BranchConfigServiceImpl` (evitando *self-invocation* en `this.getString()`), `RolePermissionService` y lecturas base de catálogo (`getActiveMenuForBranch`, `getActiveCombosForBranch`, `getModifierGroups`, `getCatalogBaseCosts`).
  3. **Regla estricta IN/OUT:** toda escritura debe invalidar la clave/prefijo afectado (`@TransactionalEventListener(phase = AFTER_COMMIT)` / `@CacheEvict` específico; **prohibido `allEntries = true`** en cachés multi-tenant). Solo cachear DTOs/Records inmutables, nunca entidades JPA.
  4. **Exclusión obligatoria:** prohibido cachear stock/Kardex (`modules.inventory`), cupos de turno en vivo (`ShiftMenuItem`, `BranchServiceSession`), órdenes (`modules.pos`) o caja (`modules.finance`).
  5. Barrido seguro de consultas JPA (`existsByIdAndTenantId` para validaciones sin hidratar entidad y `getReferenceById` en inserciones `@ManyToOne` únicamente cuando el `tenantId`/existencia ya esté verificado).

---

<a id="pb-087"></a>
### PB-087 [AUTH/SEC/UX] [SEGURIDAD]: Sesión Segura (`HttpOnly` Cookie + Access Token en RAM) Compatible con POS Offline y Futuro Kiosko `GYM`
- **Categoría:** Seguridad de Sesión & UX Operativa
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado en Sprint 9A (TASK-903 — ADR-0035)`
- **Alcance Funcional y Técnico:**
  1. Migrar Refresh Token fuera de `localStorage` hacia cookie `HttpOnly; Secure; SameSite=...` manteniendo Access Token de corta vida en memoria RAM (Signal/Estado), con protección anti-CSRF específica en `/refresh` y `/logout` (`Origin` / header explícito).
  2. **Salvaguarda POS Offline (`ADR-0003`):** ante recarga (`F5`) sin red (`status === 0`), preservar operación local en cola Dexie si había sesión offline autorizada y refrescar al reconectar.
  3. **Salvaguarda Futuro Kiosko `GYM`:** no bloquear terminales permanentes de asistencia/huella cada 15 minutos — el silent refresh mantiene viva la sesión mientras exista red y documentar/preparar excepción de `IdleTimerService` + sesión/token dedicada de alcance mínimo para futuros kioskos de asistencia.

---

<a id="pb-088"></a>
### PB-088 [SEC/BACKOFFICE] [SEGURIDAD]: Rate Limiting Adaptativo en Auth/Onboarding Parametrizable desde Backoffice
- **Categoría:** Seguridad API & Control Plane
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado en Sprint 9A (TASK-904 — ADR-0036, Caffeine + V33)`
- **Alcance Funcional y Técnico:**
  1. Proteger endpoints públicos sensibles (`/api/v1/auth/login`, `/refresh`, `/onboarding`, `/check-slug`) con cubetas sobre Caffeine/Bucket4j devolviendo `429 Too Many Requests` + `Retry-After` (`ProblemDetail`).
  2. Utilizar clave compuesta `(IP + identificador de login/tenant)` para frenar fuerza bruta sobre Argon2id sin bloquear sucursales donde múltiples cajas comparten la misma IP pública (NAT), más un umbral amplio por IP.
  3. Exponer los parámetros en `platform_settings` (`PlatformSettingsService` + UI Backoffice `PlatformSettingsPage`) con valores por defecto seguros desde `application.yml`, documentando claramente si requieren reinicio o aplican al regenerar ventanas/caché.

---

<a id="pb-089"></a>
### PB-089 [CORE/AUDIT/DB] [AUDITORÍA]: Módulo `core.audit` Orientado a Eventos No Bloqueante y Tabla Particionable
- **Categoría:** Auditoría, Core & BD -> OWASP A09
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado en Sprint 9A (TASK-905 — ADR-0036, V34)`
- **Alcance Funcional y Técnico:**
  1. Materializar `core.audit` mediante eventos Spring Modulith (`@ApplicationModuleListener` + `@Async` no bloqueante) para eventos de seguridad y mutaciones críticas (`SUSPICIOUS_TOKEN_REUSE_DETECTED`, fallos reiterados de login, cambios de roles/permisos, reseteos de PIN/clave, anulaciones y ajustes sensibles), usando transacción independiente (`REQUIRES_NEW`) cuando el evento ocurra dentro de un flujo que lanza excepción.
  2. Diseñar la tabla `tenant_audit_logs` (Flyway) preparada para **particionamiento declarativo mensual (`PARTITION BY RANGE (created_at)`)** en PostgreSQL 16, índice compuesto `(tenant_id, created_at DESC)` y estrategia de mantenimiento/retención periódica.

---

<a id="pb-091"></a>
### PB-091 [UX/UI] [DESIGN-SYSTEM]: Proceso UX/UI (Stitch + Prototipos) y Evolución del Sistema de Diseño v3.1
- **Categoría:** Experiencia de Usuario, Sistema de Diseño & Calidad Visual
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado ✅ — Sprint 9B (TASK-906; consolida PB-084)`
- **Alcance Funcional y Técnico:**
  1. Establecer flujo estándar **Design-First ligero** antes de codificar nuevas pantallas (especialmente vertical `GYM`): especificación UX + generación/iteración visual (Google Stitch o mockups/prototipos HTML interactivos) $\rightarrow$ validación con el usuario $\rightarrow$ implementación fiel sobre tokens del Design System (`docs/sdd/05_design_system.md`).
  2. Evolucionar TailwindAdmin v3.0 $\rightarrow$ **v3.1**: mejorar escala tipográfica mínima legible, reducir sobrecarga en modales (adoptar *Slide-Over Drawers* / paneles progresivos cuando corresponda), estandarizar micro-animaciones fluidas respetando `prefers-reduced-motion`, y resolver contraste tonal Dark/Light (`PB-084`).

---

<a id="pb-092"></a>
### PB-092 [POS/CATALOG] [ARQ]: Generalización Agnóstica del POS y Catálogo para Servicios y Productos (Retrocompatible)
- **Categoría:** Arquitectura Multi-Rubro, POS & Catálogo
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado ✅ — Sprint 9B (TASK-907, V35)`
- **Alcance Funcional y Técnico:**
  1. Cablear `VerticalProfileService` y `VerticalCapabilitiesDto` en `pos.component` y `catalog.component` para aislar características exclusivas de Restaurante (`hasServiceModalities`, `hasKitchenComanda`, `hasDailyMenus`, `hasModifiers`, `hasRecipes`) garantizando **100% retrocompatibilidad** con tenants `RESTAURANT` y sentando la base POS Retail + Servicios.
  2. Incorporar clasificación binaria agnóstica de ítem vendible (`item_type`: `PHYSICAL_PRODUCT` | `SERVICE`) en `dishes` (sin acoplar conceptos de suscripción en Catálogo ni en `order_items`) permitiendo venta mixta en un mismo ticket (ej. servicio + bebida/snack).
  3. Añadir referencia lógica opcional `customer_id` (`UUID NULL`, sin FK cruzada) en `orders`, `CreateOrderRequest`, `OrderDto`, `OrderPaidEvent` y `OrderCancelledEvent` (útil para Gimnasio, Retail y futura facturación por CI/NIT en Restaurante, conservando `customer_name` referencial), preservando compatibilidad offline en Dexie.js (`ADR-0003`).

---

<a id="pb-093"></a>
### PB-093 [CUSTOMERS] [BACKEND/UI]: Módulo Transversal `modules.customers` (CRM Multi-Rubro + Especialización `customer_fitness_profiles`)
- **Categoría:** CRM Operativo & Multi-Rubro
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado ✅ — Sprint 9B (TASK-908, V36)`
- **Alcance Funcional y Técnico:**
  1. Crear módulo Spring Modulith independiente `modules.customers` con aislamiento estricto `(tenant_id, home_branch_id)`, API pública (`CustomerPublicApi`) y evento de dominio `CustomerCreatedEvent` (para habilitar disparadores como pases de prueba gratuitos).
  2. Mantener la tabla transversal `customers` 100% agnóstica al rubro: `document_type` (`CI`\|`NIT`\|`PASSPORT`), `document_number` (único por tenant cuando presente), `full_name`, `phone`, `email`, `birth_date`, `photo_url` (reutilizando `<app-image-cropper-modal>`, `MediaStorageService` y ruta `/uploads/customers/**`), `notes` y `status` (`ACTIVE`\|`INACTIVE`).
  3. Especializar datos exclusivos del vertical Gimnasio en tabla 1:1 opcional `customer_fitness_profiles` (`emergency_contact_name`, `emergency_contact_phone`, `medical_notes`, `medical_clearance_until`), manteniendo cero columnas `NULL` de gimnasio en Restaurante/Retail y preparando terreno para `PB-097`.

---

<a id="pb-094"></a>
### PB-094 [SUBSCRIPTIONS/GYM] [BACKEND/UI]: Módulo `modules.subscriptions` — Motor de Planes, Disparadores `N:M`, Multi-Plan y Congelamiento
- **Categoría:** Vertical Gimnasio — Motor de Suscripciones y Servicios
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado ✅ — Sprint 9B (TASK-909, V37)`
- **Alcance Funcional y Técnico:**
  1. Crear módulo Spring Modulith cohesionado `modules.subscriptions` que escucha eventos de `modules.pos` (`OrderPaidEvent`, `OrderCancelledEvent`) y de `modules.customers` (`CustomerCreatedEvent`) mediante `@ApplicationModuleListener`, usando referencias lógicas UUID sin FKs físicas entre módulos.
  2. Configurar **Planes de Suscripción** (`subscription_plans`) y **Disparadores `N:M`** (`subscription_plan_triggers`: por `CATALOG_ITEM` de POS o por `CUSTOMER_ONBOARDING`/alta directa para pruebas gratuitas), reutilizando el componente existente del creador de ítems de Catálogo desde la UI del plan para crear opcionalmente su servicio vendible.
  3. Soportar modalidad `DURATION` o `SESSION_PACK`, **múltiples suscripciones activas simultáneas por cliente** (`customer_subscriptions` con `@Version`), alcance multi-sucursal, restricciones de día/horario y límite diario, congelamiento (`subscription_freezes` sobre `customer_subscriptions`, prorrogando únicamente `end_date`), ciclo de vida con **Patrón State**, ajuste de fecha de inicio diferida en el propio módulo de suscripciones y anulación auditable sin borrado físico (`CANCELLED`, automática si `used_count == 0` y parametrizable vía `SystemParameter` si `used_count > 0`).

---

<a id="pb-095"></a>
### PB-095 [SUBSCRIPTIONS/ACCESS] [BACKEND/UI]: Submódulo de Control de Acceso en `modules.subscriptions` (Credenciales `1:N`, Motor de Decisión, SSE Push-Viewport y Kiosko)
- **Categoría:** Vertical Gimnasio — Control de Asistencia y Acceso
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado ✅ — Sprint 9B (TASK-910, V37)`
- **Alcance Funcional y Técnico:**
  1. Integrar con alta cohesión dentro de `modules.subscriptions` las tablas `access_credentials` (`1:N` por cliente: `QR_DIGITAL` hoy; listo para múltiples huellas/RFID en Nivel 2) y `attendance_logs`, ejecutando la evaluación y descuento atómico (`@Version`) en una misma transacción ACID.
  2. Implementar el motor de check-in combinando **Chain of Responsibility** + **Specification** (estado/gracia, sede, horario, límite diario, saldo de sesiones, anti-rebote condicional por estrategia `LIMITED_ONLY`\|`ALL_PLANS`\|`DISABLED`) + **Strategy** parametrizable para multi-plan (`PRESERVE_LIMITED_FIRST` vs `CONSUME_LIMITED_FIRST`), más emisión de `AccessCheckInRecordedEvent` hacia un **broadcaster SSE (`fetch` streaming + `Authorization`)**.
  3. **Marcación Nivel 1 y Modos UI:** ingreso por **CI** + **QR Carnet Digital por cámara web**; modo offline configurable (`READ_ONLY_CACHE` vs `OPTIMISTIC_ALLOW` encolando `OFFLINE_OPTIMISTIC` en Dexie); **(a)** Vista completa de Recepción, **(b)** **Sidebar Vivo transversal push-viewport (`100vh`, patrón `TASK-810`)** con tarjeta hero del último ingreso + lista de tarjetas compactas clicables al Drawer de suscripción (`access:live_feed`), y **(c)** **Terminal Kiosko `/gym/kiosk`** con permiso mínimo exclusivo `access:checkin_kiosk` (compatible con `TASK-903`).

---

<a id="pb-096"></a>
### PB-096 [GYM/ONBOARDING/NAV] [ERP/BO]: Activación de Plantilla `GYM`, Navegación Dinámica, Onboarding Fitness y Quick Wins MVP v1
- **Categoría:** Vertical Gimnasio — Activación E2E y Experiencia Operativa
- **Prioridad:** `P1 - Alta`
- **Estado:** `Completado ✅ — Sprint 9B (TASK-911)`
- **Alcance Funcional y Técnico:**
  1. Habilitar `BusinessVertical.GYM` (`enabled = true`, `comingSoon = false`) en `VerticalProfileCatalog`, Backoffice (`TenantsPage`) y Onboarding, extendiendo `VerticalCapabilitiesDto` (`hasCustomers`, `hasSubscriptions`, `hasAccessControl`) y añadiendo presets de Onboarding para Gimnasio (*Gimnasio Musculación*, *Box Funcional / Crossfit*, *Vacío*) con planes y snacks de ejemplo.
  2. Adaptar `NavigationRegistryService` para renderizar el menú específico de `GYM` (Recepción/Asistencia, Socios, Planes y Membresías, POS Mostrador, Caja, Inventario Snacks, Finanzas) ocultando elementos gastronómicos.
  3. Incorporar *Quick Wins* de alto valor operativo para MVP v1 (a confirmar en co-diseño): panel de **membresías por vencer (3–5 días)** con acceso rápido a renovación en POS / recordatorio WhatsApp (`wa.me`), venta exprés de **Pase Diario / Visita**, contador de **ingresos del día** e historial de asistencias en ficha del socio.
