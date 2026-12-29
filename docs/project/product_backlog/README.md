---
title: "Product Backlog Vivo — Iniciativas, Hitos (Features) y Priorización"
category: "product-backlog"
tags:
  - backlog
  - initiatives
  - milestones
  - features
  - roadmap
  - sdd
last_updated: "2026-12-10"
status: "active"
---

# 📋 Product Backlog Vivo — Iniciativas e Hitos (`PB-XXX`)

Este documento constituye el **Mapa Central del Product Backlog Pendiente**, organizado bajo la taxonomía de **3 niveles**:

1. **Iniciativa (`INI-XX`):** Dirección estratégica multi-sprint del producto.
2. **Hito / Feature (`PB-XXX`):** Capacidad entregable de negocio con prioridad (`P0`–`P3`); puede evolucionar a lo largo de uno o varios sprints.
3. **Ejecución en Sprint (`TASK-XXXX` / `BUG-XXXX`):** Unidades atómicas extraídas hacia [`docs/tasks.md`](../../tasks.md) que nacen y mueren dentro del Sprint activo.

> [!NOTE]
> **Higiene de Contexto (Backlog Limpio):** Todos los ítems completados hasta el **Sprint 9** (incluyendo `PB-068` resuelto en Sprint 7 y `PB-085`–`PB-096` en Sprint 9) residen archivados en [`docs/project/sprints/README.md`](../sprints/README.md). Aquí permanecen **exclusivamente Hitos/Features pendientes o en evolución**.  
> **Siguiente ID Libre:** **`PB-117`** (`PB-001`–`PB-116` asignados sin colisiones).

| Nivel de Prioridad | Enfoque Operativo | Archivo de Especificación |
| :--- | :--- | :--- |
| 🔴 **P0 (Crítica)** | Bloqueantes de salida a producción comercial (`PB-106` — `Go-Live v1.0.0` en `tecton.work`) | [**`00_prioridad_p0_critica.md`**](./00_prioridad_p0_critica.md) |
| 🟠 **P1 (Alta)** | Hitos estratégicos activos (Gimnasio v2, Rendimiento/Capacidad, Inventario Genérico, Caché y BI) | [**`01_prioridad_p1_alta.md`**](./01_prioridad_p1_alta.md) |
| 🟡 **P2 (Media)** | Seguimiento Fitness, PWA, Idempotencia, Fiscal, Web/SEO y Deuda Arquitectónica | [**`02_prioridad_p2_media.md`**](./02_prioridad_p2_media.md) |
| 🟢 **P3 (Baja / Futuro)** | Salón Interactivo, KDS Cocina, Reservas de Mesas y Gobernanza Avanzada | [**`03_prioridad_p3_baja_futuro.md`**](./03_prioridad_p3_baja_futuro.md) |

---

## 🧭 Mapa por Iniciativas Estratégicas

### `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
> Evolución funcional de verticales de negocio (con **Gimnasio v2** como punta de lanza y extracción transversal de capacidades aplicables a cualquier rubro), POS, CRM y experiencia móvil/offline.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-099** | Evolución Gimnasio v2 y POS Multi-Pago (Pago Mixto, Voz en Accesos, Pase Diario y Teclado Independiente) | **P1** | `En Análisis` | Sprint 10 *(Hilo B)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-099) |
| **PB-104** — Gestión de Coaches / Colaboradores *(evolucionado a `PB-109` + `PB-110`)* | **P1** | `Reemplazado por PB-109/PB-110` | Sprint 10 (`ADR-0041`) | [Ver en P1](./01_prioridad_p1_alta.md#pb-104) |
| **PB-109** — Personal Multi-Vertical, Coberturas y Compensación Operativa Desacoplada | **P1** | `Etapa 1 Completada` | Sprint 10 *(`ADR-0041`, `V55`)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-109) |
| **PB-110** — Horarios, Turnos, Disciplinas, Salones y Cómputo Deduplicado de Asistencias | **P1** | `Etapa 1 Completada` | Sprint 10 *(`ADR-0041`, `V55`)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-110) |
| **PB-108** — Rediseño de Navegación: Hub `⊞ Aplicaciones`, Sidebar Configurable de 1 Nivel y Empresa por Pestañas | **P1** | `Especificado y Aprobado` | Sprint 10 *(Hilo B — previo a `PB-102`)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-108) |
| **PB-097** — Control y Seguimiento Fitness de Socios (Salud, Peso y Medidas) | **P2** | `En Backlog` | Candidato Sprint 10+ | [Ver en P2](./02_prioridad_p2_media.md#pb-097) |
| **PB-098** — Evolución a PWA Completa (Service Worker, App-Shell y Sync Alto Volumen) | **P2** | `En Backlog` | Candidato Sprint 10+ | [Ver en P2](./02_prioridad_p2_media.md#pb-098) |
| **PB-082** — Acceso Multi-Tenant Avanzado sin Slug (Subdominios Wildcard / Discovery Email) | **P2** | `En Backlog` *(bajado desde P0)* | Backlog *(MVP `/t/:slug` cubierto)* | [Ver en P2](./02_prioridad_p2_media.md#pb-082) |
| **PB-113** — Carga Masiva de Datos Legacy vía CSV / Plantilla Estándar *(v1: Clientes; luego Productos)* | **P2** | `En Backlog` | Post-GoLive | [Ver en P2](./02_prioridad_p2_media.md#pb-113) |
| **PB-054** — Encargos Programados Avanzados (`Scheduled Pickups & Kitchen Queue`) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-054) |
| **PB-009** — Mapa Visual Interactivo de Distribución de Mesas | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-009) |
| **PB-010** — Panel KDS Táctil con Métricas de Despacho en Cocina | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-010) |
| **PB-038** — Gestión de Reservas, Capacidad de Salón y Asignación | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-038) |
| **PB-051** — Proveedor de Mapas para Selección de Ubicación en Onboarding | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-051) |
| **PB-052** — Auditoría y Estandarización de Paletas Visuales (WCAG AA) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-052) |

---

### `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
> Redefinición profunda de Inventario como módulo de primer nivel **100% genérico** (costos, lotes, compras, materias primas, productos directos y base para futuros activos fijos), integrado de forma opcional y desacoplada con POS/Catálogo.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-100** — Redefinición Integral de Inventario Independiente (Núcleo, Lotes, Costos, Compras, Materias Primas, Productos Directos e Integración POS; base Activos Fijos) | **P1** | `En Análisis` | Sprint 10 *(Hilo C: Spec)* → Sprint 11 *(Build)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-100) |
| **PB-004** — Transferencias de Stock entre Sucursales (`StockTransfer`) | **P1** | `En Backlog` | Post-núcleo `PB-100` | [Ver en P1](./01_prioridad_p1_alta.md#pb-004) |
| **PB-033** — Modelo de Inventario Parametrizable (Almacén Central vs Sucursal) | **P1** | `En Backlog` | Post-núcleo `PB-100` | [Ver en P1](./01_prioridad_p1_alta.md#pb-033) |
| **PB-111** — Módulo Independiente de Proveedores, Compras y Cuentas por Pagar | **P3** | `En Backlog` | Futuro *(separado de `PB-109`)* | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-111) |
| **PB-014** — Polimorfismo e Inyección Dinámica del Strategy Pattern en Kardex | **P2** | `En Backlog` | Deuda técnica Kardex | [Ver en P2](./02_prioridad_p2_media.md#pb-014) |

---

### `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
> Medición empírica de los límites reales de capacidad (tenants/usuarios concurrentes) en la infraestructura actual mediante pruebas de estrés automatizables, optimización de cuellos de botella, validación de postura de seguridad y hoja de ruta de escalamiento.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-101** — Auditoría de Rendimiento, Pruebas de Estrés, Dimensionamiento de Capacidad y Postura de Seguridad en Infraestructura Actual | **P1** | `Especificado y Aprobado` | Sprint 10 *(Hilo A)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-101) |
| **PB-102** — Caché de Menús Dinámicos y Permisos/Programas Efectivos por Tenant y Rubro | **P1** | `Especificado y Aprobado` | Sprint 10 *(Hilo A, tras `PB-108`)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-102) |
| **PB-105** — Gobernanza Transversal de Ciclo de Vida, Soft Delete (`deleted_at`), Impacto en Dependencias y Papelera Centralizada *(absorbe `PB-056`)* | **P1** | `Oleada 1 Cerrada · Oleadas 2–3 Especificadas` | Sprint 10 *(Hilo D: Papelera/RBAC + Oleadas 2–3)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-105) |
| **PB-115** — Evolución del Proceso IA-Humano (SDD vs ODD), Higiene de Contexto, Compactación de Tokens y Auditoría de Pruebas | **P1** | `En Backlog` | **Sprint 11** *(Post-Salida a Producción)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-115) |
| **PB-116** — Análisis de Explotación de Capacidades Nativas de PostgreSQL 19 (UUIDv7, Async I/O, Skip Scans, `REPACK`, `ON CONFLICT DO SELECT` y SQL/JSON `jsonb`) | **P1** | `En Backlog` | **Sprint 11+** *(Post-Salida a Producción)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-116) |
| **PB-090** — Idempotencia Transversal (`Idempotency-Key`) en Caja, Inventario y Suscripciones | **P2** | `En Backlog` | Candidato Sprint 10+ | [Ver en P2](./02_prioridad_p2_media.md#pb-090) |
| **PB-006** — Desacoplamiento y Compatibilidad Multi-Motor SQL | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-006) |
| **PB-013** — Evolución a Modelo de Dominio Rico (`Rich Domain Model`) | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-013) |
| **PB-015** — Extracción de Generador de Secuencia Diaria de Órdenes (`SRP`) | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-015) |
| **PB-053** — Extracción del Motor Transversal de Autorizaciones (`core.authorization`) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-053) |
| **PB-112** — Motor Genérico de Automatización por Eventos (`ECA: Evento → Condición → Acción`) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-112) |

---

### `INI-04` — Inteligencia de Negocio, Reportería Interactiva, Fiscal y Presencia Digital SaaS
> Centro de reportería screen-first (gráficos + tablas + impresión bajo demanda), analítica de rentabilidad, consolidación multi-sucursal, facturación electrónica oficial y madurez web/SEO.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-103** — Centro de Reportería Interactiva Screen-First (Gráficos, Tablas e Impresión bajo Demanda) | **P1** | `En Análisis` | Sprint 10 *(Hilo B: Accesos + Coaches)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-103) |
| **PB-024** — Panel de Analítica, Métricas de Negocio y Rentabilidad Neta (`modules.analytics`) | **P1** | `En Backlog` | Post-núcleo Inventario `PB-100` | [Ver en P1](./01_prioridad_p1_alta.md#pb-024) |
| **PB-005** — Consolidación Financiera y Reportería Multi-Sucursal | **P1** | `En Backlog` | Futuro | [Ver en P1](./01_prioridad_p1_alta.md#pb-005) |
| **PB-007** — Facturación Electrónica Oficial | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-007) |
| **PB-064** — Separación de Dominios (`app.` vs raíz) y Aislamiento de Reputación Email | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-064) |
| **PB-065** — SEO Técnico (`sitemap.xml`, `robots.txt`) e Imagen `og:image` | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-065) |
| **PB-066** — Analítica de Producto para Embudo de Onboarding | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-066) |
| **PB-067** — Gobernanza de Cookies, Banner Simétrico y Carga Diferida | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-067) |

---

### `INI-05` — Salida a Producción (`Go-Live v1.0.0` — `tecton.work`) y Comunicaciones Agnósticas
> Línea de trabajo integral de lanzamiento comercial de `v1.0.0` sobre OCI (`tecton.work`): motor agnóstico de correo transaccional administrado desde Backoffice (adaptador inicial Brevo), estudio de mensajería operativa Telegram Bot API, hardening same-origin/CI-CD/housekeeping, seguridad delta, certificación Staging + Restore Drill, monitoreo externo y corte final.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-106** — Salida a Producción (`Go-Live v1.0.0` — `tecton.work`, Motor Agnóstico de Correo en Backoffice, Hardening, Staging QA, Monitoreo y Corte) | **P0** | `En Ejecución` | Sprint 10 *(Hilo E)* | [Ver en P0](./00_prioridad_p0_critica.md#pb-106) |
| **PB-107** — Integración de Mensajería Operativa con Telegram Bot API (Canal Desacoplado de Alertas) | **P1** | `Spec Aprobada` | Sprint 10 *(Fase 1–2 `ADR-0043`)* · **Sprint 11** *(Build)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-107) |
| **PB-114** — Migración Única Controlada de Datos de Empresa (Staging $\rightarrow$ Producción) | **P2** | `En Backlog` | Pre/Post-GoLive | [Ver en P2](./02_prioridad_p2_media.md#pb-114) |
