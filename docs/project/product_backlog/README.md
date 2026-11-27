---
title: "Product Backlog Vivo y Matriz de Priorización"
category: "product-backlog"
tags:
  - backlog
  - roadmap
  - requirements
  - priorities
  - sdd
last_updated: "2026-11-25"
status: "active"
---

# 📋 Product Backlog Vivo y Matriz de Priorización

Este documento constituye el **Índice Central del Backlog Pendiente** del Sistema (`POS + ERP + Backoffice SaaS`).

> [!NOTE]
> **Higiene de Contexto (Backlog Limpio):** Todos los ítems completados en los Sprints 1–6 fueron archivados en sus respectivos backlogs históricos dentro de [`docs/project/sprints/README.md`](../sprints/README.md). Aquí se mantienen **exclusivamente los requerimientos pendientes o parciales** para optimizar tokens y enfoque operativo.  
> **Siguiente ID Libre:** **`PB-099`** (histórico correlativo `PB-001`–`PB-098` sin colisiones).

| Nivel de Prioridad | Enfoque Operativo | Archivo de Especificación |
| :--- | :--- | :--- |
| 🔴 **P0 (Crítica)** | Infraestructura OCI Aislada y Acceso Sin Fricción (`tenant_slug`) | [**`00_prioridad_p0_critica.md`**](./00_prioridad_p0_critica.md) |
| 🟠 **P1 (Alta)** | Estabilización UAT, Catálogo/Menús, Inventario Desacoplado, Precios, Reportería, Multi-Rubro, Guía Inicial y Wiki | [**`01_prioridad_p1_alta.md`**](./01_prioridad_p1_alta.md) |
| 🟡 **P2 (Media)** | Hardware ESC/POS, Finanzas UX, Contraste Backoffice, Multi-Rubro Devoluciones, Web/SEO y Deuda Arquitectónica | [**`02_prioridad_p2_media.md`**](./02_prioridad_p2_media.md) |
| 🟢 **P3 (Baja / Futuro)** | Salón Interactivo, KDS Cocina, Reservas de Mesas y Gobernanza Avanzada | [**`03_prioridad_p3_baja_futuro.md`**](./03_prioridad_p3_baja_futuro.md) |

---

## 📑 Tabla Maestra de Requerimientos Pendientes

| ID | Módulo / Tipo | Título del Requerimiento | Prioridad | Planificación / Sprint | Archivo |
| :--- | :--- | :--- | :---: | :--- | :--- |
| **PB-068** | `[DEVOPS/INFRA] [ARQ]` | Desacoplamiento de Infra Compartida (`Caddy`/`Dozzle`) vs App Prod en OCI | **P0** | Sprint 7 (`TASK-704`) | [Ver en P0](./00_prioridad_p0_critica.md#pb-068) |
| **PB-082** | `[AUTH/UX] [SEGURIDAD]` | Acceso Transparente Sin Fricción de `tenant_slug` (Retrocompatible) | **P0** | Sprint 7 (`TASK-707`) | [Ver en P0](./00_prioridad_p0_critica.md#pb-082) |
| **PB-077** | `[POS/FINANCE] [BUG]` | Bug: Error `{amount=El monto es obligatorio}` en Devolución / Cola Remota | **P1** | Sprint 7 (`TASK-701`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-077) |
| **PB-061** | `[CATALOG/POS] [ARQ]` | Unificación de Catálogo, Categorías Reales en Combos Dinámicos (`0..*`) y `FULL_CATALOG` | **P1** | Sprint 7 (`TASK-708`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-061) |
| **PB-078** | `[CATALOG/UI-UX] [BUG]` | Bug/UX: Notificaciones Ocultas en Modal de Combo, Vista Embebida e Inferencia de Código | **P1** | Sprint 7 (`TASK-709`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-078) |
| **PB-079** | `[CATALOG/POS] [NEGOCIO]` | Reestructuración de Catálogo (`Platos`, `Menús`, `Insumos`), Menús por Día y Apertura | **P1** | Sprint 7 (`TASK-710`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-079) |
| **PB-063** | `[CONFIG/POS/DEXIE] [ARQ]` | Cableado de Parámetros, Selector `InventoryStrategy` y Caché Offline Combos/Menús | **P1** | Sprint 7 (`TASK-711`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-063) |
| **PB-071** | `[INVENTORY/ARQ] [ARQ]` | Rediseño y Desacoplamiento Total de Inventario (Agnóstico al Rubro) y Sync Insumos ↔ Stock | **P1** | Sprint 7 (`TASK-712`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-071) |
| **PB-070** | `[INVENTORY] [NEGOCIO]` | Carga Múltiple/En Lote de Stock desde Facturas o Notas de Compra y Bitácora | **P1** | Sprint 7 (`TASK-713`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-070) |
| **PB-073** | `[POS/CATALOG] [NEGOCIO]` | Motor de Precios Condicionales por Combinación y Descuentos Granulares (Ítem / Total) | **P1** | Sprint 7 (`TASK-714`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-073) |
| **PB-074** | `[POS/RBAC] [NEGOCIO]` | Reasignación Libre de Precios por Cajero Autorizado (RBAC/Config) y Precio Base Visible | **P1** | Sprint 7 (`TASK-715`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-074) |
| **PB-075** | `[REPORTING/POS/FINANCE] [ARQ]` | Motor de Plantillas de Reportes en Texto, Tickets Minimalistas y Reimpresión en Finanzas | **P1** | Sprint 7 (`TASK-716`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-075) |
| **PB-072** | `[GLOBAL/POS] [ARQ]` | Arquitectura Base Multi-Rubro (`VerticalProfile`), Desacoplamiento `Inventory ↔ Catalog` y Menú 2 Niveles | **P1** | Sprint 8 ✅ (`TASK-801`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-072) |
| **PB-083** | `[AUTH/ONBOARDING] [UX]` | Rediseño Split-Screen Unificado de Onboarding (3 Pasos) y Login con Detección de Slug | **P1** | Sprint 8 ✅ (`TASK-807`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-083) |
| **PB-049** | `[ONBOARDING] [UX]` | Guía Inicial Interactiva en Side Panel (`Paso 0` `/t/:slug`) + Spotlight Visual (`driver.js`) | **P1** | Sprint 8 ✅ (`TASK-804`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-049) |
| **PB-062** | `[DOCS/UX] [ERP/BO]` | Wiki / Manual Web Integrado en la Aplicación para Usuario Final | **P1** | Sprint 8 ✅ (`TASK-805`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-062) |
| **PB-021** | `[INVENTORY] [NEGOCIO]` | Ciclo de Abastecimiento, Compras, Lotes y Mermas *(Parcial — articulado en `PB-070`/`PB-071`)* | **P1** | En Backlog / S7 | [Ver en P1](./01_prioridad_p1_alta.md#pb-021) |
| **PB-004** | `[INVENTORY] [NEGOCIO]` | Transferencias de Insumos entre Sucursales (`StockTransfer`) | **P1** | En Backlog | [Ver en P1](./01_prioridad_p1_alta.md#pb-004) |
| **PB-033** | `[INVENTORY] [ARQUITECTURA]` | Modelo de Inventario Centralizado vs Sucursal | **P1** | En Backlog | [Ver en P1](./01_prioridad_p1_alta.md#pb-033) |
| **PB-005** | `[FINANCE] [BI]` | Consolidación Financiera Multi-Sucursal | **P1** | En Backlog | [Ver en P1](./01_prioridad_p1_alta.md#pb-005) |
| **PB-024** | `[FINANCE] [BI]` | Panel de Analítica y Rentabilidad Neta | **P1** | En Backlog (Pospuesto) | [Ver en P1](./01_prioridad_p1_alta.md#pb-024) |
| **PB-081** | `[POS] [UI/UX]` | Auditoría y Limpieza del Botón *"Opciones del turno"* sin Acciones en POS | **P2** | Sprint 7 (`TASK-702`) | [Ver en P2](./02_prioridad_p2_media.md#pb-081) |
| **PB-069** | `[BACKOFFICE] [UI/UX]` | Corrección de Contraste en Modo Oscuro en Backoffice (Observabilidad y Nav) | **P2** | Sprint 7 (`TASK-703`) | [Ver en P2](./02_prioridad_p2_media.md#pb-069) |
| **PB-050** | `[CATALOG/POS] [UI/UX]` | Edición Dinámica y Duplicación de Plantillas de Menú en Apertura de Turno | **P2** | Sprint 7 (`TASK-710`) | [Ver en P2](./02_prioridad_p2_media.md#pb-050) |
| **PB-080** | `[FINANCE] [UI/UX]` | Separación de Resumen Ejecutivo (Modal) y Detalle Completo Navegable en Finanzas | **P2** | Sprint 7 (`TASK-717`) | [Ver en P2](./02_prioridad_p2_media.md#pb-080) |
| **PB-076** | `[POS/INVENTORY] [ARQ]` | Generalización de Cancelación, Devolución y Descarte Multi-Rubro con Inventario | **P2** | Sprint 8 ✅ (`TASK-802`) | [Ver en P2](./02_prioridad_p2_media.md#pb-076) |
| **PB-008** | `[POS] [INFRA]` | Impresión Directa Multiplataforma y Hardware Térmico (ESC/POS, WiFi, Bluetooth) | **P2** | Sprint 8 ✅ (`TASK-803`) | [Ver en P2](./02_prioridad_p2_media.md#pb-008) |
| **PB-006** | `[CORE] [ARQUITECTURA]` | Desacoplamiento Multi-Motor SQL | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-006) |
| **PB-007** | `[POS] [NEGOCIO]` | Facturación Electrónica Oficial | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-007) |
| **PB-013** | `[CORE] [ARQUITECTURA]` | Evolución a Modelo de Dominio Rico | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-013) |
| **PB-014** | `[INVENTORY] [ARQUITECTURA]` | Strategy Pattern Dinámico en Kardex | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-014) |
| **PB-015** | `[POS] [ARQUITECTURA]` | Secuencia Diaria de Comandas Desacoplada | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-015) |
| **PB-064** | `[INFRA/DOMINIOS] [ARQ]` | Separación de Dominios (`app.` vs raíz) y Aislamiento de Reputación Email | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-064) |
| **PB-065** | `[WEB/SEO] [MARKETING]` | SEO Técnico (`sitemap.xml`, `robots.txt`, Search Console) e Imagen `og:image` (`1200×630`) | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-065) |
| **PB-066** | `[ANALYTICS/UX] [BI]` | Analítica de Producto para Embudo de Onboarding y Detección de Fricción | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-066) |
| **PB-067** | `[PRIVACY/COMPLIANCE] [SEG]` | Gobernanza de Cookies, Banner Simétrico (Aceptar/Rechazar) y Carga Diferida | **P2** | En Backlog | [Ver en P2](./02_prioridad_p2_media.md#pb-067) |
| **PB-084** | `[UI/UX] [THEME]` | Jerarquía Tonal y Contraste Visual en Modo Oscuro/Claro (Combos y Superficies) | **P2** | Candidato Sprint 9 *(rel. `PB-052`)* | [Ver en P2](./02_prioridad_p2_media.md#pb-084) |
| **PB-085** | `[CORE/SEC/ARQ]` | Hardening `@Version` (`409`), IP Confiable, Headers HTTP y Auditoría AOP | **P1** | Sprint 9 (`TASK-901`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-085) |
| **PB-086** | `[CORE/CATALOG/PERF]` | Caché Selectivo Multi-Tenant (`Caffeine`) y Optimización `existsBy`/`getReferenceById` | **P1** | Sprint 9 (`TASK-902`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-086) |
| **PB-087** | `[AUTH/SEC/UX]` | Sesión Segura (`HttpOnly` + RAM) Compatible con POS Offline y Kiosko `GYM` | **P1** | Sprint 9 (`TASK-903`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-087) |
| **PB-088** | `[SEC/BACKOFFICE]` | Rate Limiting Adaptativo en Auth/Onboarding Parametrizable en `platform_settings` | **P1** | Sprint 9 (`TASK-904`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-088) |
| **PB-089** | `[CORE/AUDIT/DB]` | Módulo `core.audit` Orientado a Eventos No Bloqueante y Tabla Particionable | **P1** | Sprint 9 (`TASK-905`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-089) |
| **PB-091** | `[UX/UI] [DESIGN]` | Proceso UX/UI (Stitch + Prototipos) y Evolución del Design System v3.1 *(consolida `PB-084`)* | **P1** | Sprint 9 (`TASK-906` — Co-Diseño) | [Ver en P1](./01_prioridad_p1_alta.md#pb-091) |
| **PB-092** | `[POS/CATALOG] [ARQ]` | Generalización Agnóstica del POS y Catálogo para Servicios y Productos (Retrocompatible) | **P1** | Sprint 9 (`TASK-907` — Co-Diseño) | [Ver en P1](./01_prioridad_p1_alta.md#pb-092) |
| **PB-093** | `[CUSTOMERS]` | Módulo Transversal `modules.customers` (Ficha de Socios/Clientes y Carnet QR Digital) | **P1** | Sprint 9 (`TASK-908` — Co-Diseño) | [Ver en P1](./01_prioridad_p1_alta.md#pb-093) |
| **PB-094** | `[SUBSCRIPTIONS/GYM]` | Módulo `modules.subscriptions` (Planes de Gimnasio, Multi-Plan y Reglas de Vigencia) | **P1** | Sprint 9 (`TASK-909` — Co-Diseño) | [Ver en P1](./01_prioridad_p1_alta.md#pb-094) |
| **PB-095** | `[ACCESS/GYM]` | Módulo `modules.access_control` (Marcación Nivel 1 CI + QR Cámara, Sidebar Vivo y Kiosko) | **P1** | Sprint 9 (`TASK-910` — Co-Diseño) | [Ver en P1](./01_prioridad_p1_alta.md#pb-095) |
| **PB-096** | `[GYM/ONBOARDING]` | Activación de Plantilla `GYM`, Menú Dinámico, Onboarding Fitness y Quick Wins MVP v1 | **P1** | Sprint 9 (`TASK-911` — Co-Diseño) | [Ver en P1](./01_prioridad_p1_alta.md#pb-096) |
| **PB-090** | `[CORE/FINANCE/INV]` | Idempotencia Transversal (`Idempotency-Key`) en Caja, Inventario y Suscripciones | **P2** | Backlog / Candidato Sprint 10 | [Ver en P2](./02_prioridad_p2_media.md#pb-090) |
| **PB-097** | `[GYM/CRM] [NEGOCIO]` | Módulo de Control y Seguimiento Fitness de Socios (Salud, Peso y Medidas) | **P2** | Backlog / Candidato Sprint 10+ | [Ver en P2](./02_prioridad_p2_media.md#pb-097) |
| **PB-098** | `[FRONTEND/OFFLINE]` | Evolución a PWA Completa (Service Worker, App-Shell y Sync Offline Alto Volumen) | **P2** | Backlog / Candidato Sprint 10+ | [Ver en P2](./02_prioridad_p2_media.md#pb-098) |
| **PB-009** | `[SALON] [UI/UX]` | Mapa Visual Interactivo de Mesas | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-009) |
| **PB-010** | `[POS] [UI/UX]` | Panel KDS Táctil con Métricas de Despacho | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-010) |
| **PB-038** | `[SALON] [NEGOCIO]` | Gestión de Reservas y Capacidad de Salón | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-038) |
| **PB-051** | `[ONBOARDING] [GIS]` | Proveedor de Mapas para Ubicación de Sucursal | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-051) |
| **PB-052** | `[THEME] [UI/UX]` | Auditoría de Contraste y Normalización de Temas | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-052) |
| **PB-053** | `[CORE] [ARQUITECTURA]` | Extracción Transversal del Motor de Autorizaciones | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-053) |
| **PB-054** | `[POS] [OPERACIONES]` | Módulo Avanzado de Encargos Programados (`Scheduled Pickups`) | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-054) |
| **PB-055** | `[CONFIG/FINANCE] [NEGOCIO]` | Parametrización de Métodos de Pago Habilitados por Sucursal | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-055) |
| **PB-056** | `[CORE] [ARQUITECTURA/DATOS]` | Gobernanza de Eliminación Lógica (`Soft Deletes`) y Trazabilidad | **P3** | En Backlog | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-056) |
