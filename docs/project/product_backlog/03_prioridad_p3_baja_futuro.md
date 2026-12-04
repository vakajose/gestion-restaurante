---
title: "Product Backlog: Prioridad P3 (Baja Prioridad / Futuro)"
category: "product-backlog"
priority: "P3"
tags:
  - backlog
  - p3
  - low-priority
  - future
  - salon
  - kds
last_updated: "2026-12-04"
status: "active"
---

# 🟢 Product Backlog — Prioridad P3 (Baja Prioridad / Futuro)

> [!NOTE]
> **Definición de Prioridad P3:** Funcionalidades avanzadas, módulos complementarios y extensiones futuras que se abordarán en etapas maduras del producto o ante demanda específica de mercado.  
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P0](./00_prioridad_p0_critica.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P2](./02_prioridad_p2_media.md)

---

## Índice de Hitos P3

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado |
| :--- | :---: | :--- | :--- |
| **PB-009** | `INI-01` | Mapa Visual Interactivo de Distribución de Mesas | `En Backlog` |
| **PB-010** | `INI-01` | Panel KDS Táctil con Métricas de Despacho en Cocina | `En Backlog` |
| **PB-038** | `INI-01` | Módulo de Gestión de Reservas, Capacidad de Salón y Asignación | `En Backlog` |
| **PB-051** | `INI-01` | Integración de Proveedor de Mapas para Selección de Ubicación en Onboarding | `En Backlog` |
| **PB-052** | `INI-01` | Auditoría y Estandarización de Paletas Visuales para Temas Dinámicos | `En Backlog` |
| **PB-054** | `INI-01` | Módulo Avanzado de Encargos Programados (`Scheduled Pickups & Kitchen Queue`) | `En Backlog` |
| **PB-055** | `INI-01` | Parametrización de Métodos de Pago Habilitados por Sucursal | `En Backlog` |
| **PB-053** | `INI-03` | Desacoplamiento y Extracción del Motor Transversal de Autorizaciones (`core.authorization`) | `En Backlog` |
| **PB-056** | `INI-03` | Gobernanza de Eliminación Lógica (`Soft Deletes`) y Trazabilidad Histórica | `En Backlog` |

---

## Detalle de Hitos P3

<a id="pb-009"></a>
### PB-009 [`INI-01`] [SALON/UI]: Mapa Visual Interactivo de Distribución de Mesas
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Editor interactivo drag & drop para diagramar salones y terrazas, con visualización gráfica del estado de mesas en tiempo real.

---

<a id="pb-010"></a>
### PB-010 [`INI-01`] [POS/KDS]: Panel KDS Táctil con Métricas de Despacho en Cocina
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Pantalla táctil interactiva para cocina/preparación con cronómetros por orden y métricas de tiempos de despacho.

---

<a id="pb-038"></a>
### PB-038 [`INI-01`] [SALON]: Módulo de Gestión de Reservas, Capacidad de Salón y Asignación de Mesas
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Agenda de reservas por fecha, turno y sucursal, asignación de mesas/sillas con control de capacidad máxima y estados (`PENDIENTE`, `CONFIRMADA`, `CLIENTE_SENTADO`, `CANCELADA`, `NO_SHOW`).

---

<a id="pb-051"></a>
### PB-051 [`INI-01`] [ONBOARDING/GIS]: Integración de Proveedor de Mapas para Selección de Ubicación en Onboarding
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Selector de coordenadas geográficas (`latitude`, `longitude`) con geocodificación inversa (Leaflet/OSM) preservando ingreso manual offline.

---

<a id="pb-052"></a>
### PB-052 [`INI-01`] [THEME/A11Y]: Auditoría y Estandarización de Paletas Visuales para Temas Dinámicos
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Auditoría WCAG AA (`>= 4.5:1`) en todas las variantes de color y modos Claro/Oscuro del Design System.

---

<a id="pb-054"></a>
### PB-054 [`INI-01`] [POS/OPERACIONES]: Módulo Avanzado de Encargos Programados (`Scheduled Pickups`)
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Agenda cronológica de entregas (`pickup_scheduled_time` en `TIMESTAMPTZ`), alertas previas y gestión de señas parciales.

---

<a id="pb-055"></a>
### PB-055 [`INI-01`] [CONFIG/FINANCE]: Parametrización de Métodos de Pago Habilitados por Sucursal
- **Iniciativa:** `INI-01` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Parámetros multinivel (`payment.cash_enabled`, `payment.digital_methods_enabled`) para restringir dinámicamente medios de cobro por sucursal en el checkout POS.

---

<a id="pb-053"></a>
### PB-053 [`INI-03`] [CORE/ARQ]: Extracción del Motor Transversal de Autorizaciones (`core.authorization`)
- **Iniciativa:** `INI-03` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Extraer `AuthorizationRequest` desde `modules.finance` hacia un módulo transversal para soportar autorizaciones en compras masivas, mermas extraordinarias o RRHH sin depender de `cash_shift_id`, pasando `ApplicationModules.verify()`.

---

<a id="pb-056"></a>
### PB-056 [`INI-03`] [CORE/DATOS]: Gobernanza de Eliminación Lógica (`Soft Deletes`) y Trazabilidad Histórica
- **Iniciativa:** `INI-03` | **Prioridad:** `P3 - Baja` | **Estado:** `En Backlog`
- **Alcance:** Estandarizar columnas `deleted_at` / `deleted_by` y filtros JPA `@SQLRestriction("deleted_at IS NULL")` en entidades maestras.
