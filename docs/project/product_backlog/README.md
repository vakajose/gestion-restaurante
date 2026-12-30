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
last_updated: "2026-12-29"
status: "active"
---

# 📋 Product Backlog Vivo — Iniciativas e Hitos (`PB-XXX`)

Este documento constituye el **Mapa Central del Product Backlog Pendiente**, organizado bajo la taxonomía de **3 niveles**:

1. **Iniciativa (`INI-XX`):** Dirección estratégica multi-sprint del producto.
2. **Hito / Feature (`PB-XXX`):** Capacidad entregable de negocio con prioridad (`P0`–`P3`); puede evolucionar a lo largo de uno o varios sprints.
3. **Ejecución en Sprint (`TASK-XXXX` / `BUG-XXXX`):** Unidades atómicas extraídas hacia [`docs/tasks.md`](../../tasks.md) que nacen y mueren dentro del Sprint activo.

> [!NOTE]
> **Higiene de Contexto (Backlog Limpio):** Todos los ítems completados hasta el **Sprint 10 (`v1.0.0` en producción)** — incluyendo `PB-099`, `PB-100`, `PB-101`, `PB-102`, `PB-103` (v1), `PB-104`, `PB-105`, `PB-106` y `PB-108` — residen archivados en [`docs/project/sprints/sprint_10_backlog.md`](../sprints/sprint_10_backlog.md) y [`docs/project/sprints/README.md`](../sprints/README.md). Aquí permanecen **exclusivamente Hitos/Features pendientes o en evolución**.  
> **Siguiente ID Libre:** **`PB-122`** (`PB-001`–`PB-121` asignados sin colisiones).

| Nivel de Prioridad | Enfoque Operativo | Archivo de Especificación |
| :--- | :--- | :--- |
| 🔴 **P0 (Crítica / Inmediata)** | Capacitación del primer cliente y compatibilidad de nuevos planes combinados (`PB-117` Wiki + `PB-120` Planes Multi-Disciplina y Compensación) | [**`00_prioridad_p0_critica.md`**](./00_prioridad_p0_critica.md) |
| 🟠 **P1 (Alta)** | Sprint 11 Short Releases: Branding/Logo (`PB-118`), Landing Page + SEO (`PB-119`), Telegram (`PB-107`), Optimización de Contexto/Pruebas/Estrategia Agéntica (`PB-115`), PG 19 (`PB-116`), Personal/Horarios Etapa 2 y BI/Multi-Sucursal | [**`01_prioridad_p1_alta.md`**](./01_prioridad_p1_alta.md) |
| 🟡 **P2 (Media)** | Seguimiento Fitness, PWA, Idempotencia, Carga Masiva CSV, Fiscal, Web/SEO complementario y Deuda Arquitectónica | [**`02_prioridad_p2_media.md`**](./02_prioridad_p2_media.md) |
| 🟢 **P3 (Baja / Futuro)** | Salón Interactivo, KDS Cocina, Reservas, Proveedores/CxP y Automatización ECA | [**`03_prioridad_p3_baja_futuro.md`**](./03_prioridad_p3_baja_futuro.md) |

---

## 🧭 Mapa por Iniciativas Estratégicas

### `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
> Evolución funcional de verticales de negocio, experiencia de onboarding/capacitación al usuario final, identidad de marca, POS, CRM y experiencia móvil/offline.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-117** — Rediseño de Wiki y Manuales para Usuario Final (Investigación de Estrategias + Formato Visual/Multimedia) | **P0** | `En Curso` | **Sprint 11 (Prioridad #1)** | [Ver en P0](./00_prioridad_p0_critica.md#pb-117) |
| **PB-120** — Planes Multi-Disciplina, Multi-Ingreso Diario y Motor Pluggable de Atribución/Valorización de Compensaciones *(evoluciona `PB-109`/`PB-110`)* | **P0** | `En Co-Diseño (Propuesta v2 Lista)` | **Sprint 11 (Prioridad #2)** | [Ver en P0](./00_prioridad_p0_critica.md#pb-120) |
| **PB-121** — Modo Estricto de Horarios, Salones y Cupo/Reserva de Clases en Control de Acceso (`STRICT_SCHEDULE_LOCK`) | **P1** | `En Backlog` | Sprints Futuros *(Post-`PB-120`)* | [Ver en P1](./01_prioridad_p1_alta.md#pb-121) |
| **PB-118** — Identidad Visual y Branding Tecton (Logo #3 optimizado, Favicons multi-tamaño y aplicación en ERP/Backoffice) | **P1** | `Pendiente` | **Sprint 11 (Prioridad #3)** | [Ver en P1](./01_prioridad_p1_alta.md#pb-118) |
| **PB-109** — Personal Multi-Vertical y Compensación Operativa *(Etapa 2: marcación estricta y tramos avanzados)* | **P1** | `Etapa 1 Cerrada · Etapa 2 En Backlog` | Post-feedback UAT | [Ver en P1](./01_prioridad_p1_alta.md#pb-109) |
| **PB-110** — Horarios, Turnos y Disciplinas *(Etapa 2: vínculo formal Planes ↔ Disciplinas)* | **P1** | `Etapa 1 Cerrada · Etapa 2 En Backlog` | Post-feedback UAT | [Ver en P1](./01_prioridad_p1_alta.md#pb-110) |
| **PB-097** — Control y Seguimiento Fitness de Socios (Salud, Peso y Medidas) | **P2** | `En Backlog` | Candidato Sprint 11+ | [Ver en P2](./02_prioridad_p2_media.md#pb-097) |
| **PB-098** — Evolución a PWA Completa (Service Worker, App-Shell y Sync Alto Volumen) | **P2** | `En Backlog` | Candidato Sprint 11+ | [Ver en P2](./02_prioridad_p2_media.md#pb-098) |
| **PB-082** — Acceso Multi-Tenant Avanzado sin Slug (Subdominios Wildcard / Discovery Email) | **P2** | `En Backlog` | Backlog *(MVP `/t/:slug` cubierto)* | [Ver en P2](./02_prioridad_p2_media.md#pb-082) |
| **PB-113** — Carga Masiva de Datos Legacy vía CSV / Plantilla Estándar *(v1: Clientes; luego Productos)* | **P2** | `En Backlog` | Post-GoLive | [Ver en P2](./02_prioridad_p2_media.md#pb-113) |
| **PB-054** — Encargos Programados Avanzados (`Scheduled Pickups & Kitchen Queue`) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-054) |
| **PB-009** — Mapa Visual Interactivo de Distribución de Mesas | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-009) |
| **PB-010** — Panel KDS Táctil con Métricas de Despacho en Cocina | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-010) |
| **PB-038** — Gestión de Reservas, Capacidad de Salón y Asignación | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-038) |
| **PB-051** — Proveedor de Mapas para Selección de Ubicación en Onboarding | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-051) |
| **PB-052** — Auditoría y Estandarización de Paletas Visuales (WCAG AA) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-052) |

---

### `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
> Evolución multi-sucursal y de abastecimiento sobre el núcleo estandarizado (`PB-100`, completado en Sprint 10 / `ADR-0044`).

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-004** — Transferencias de Stock entre Sucursales (`StockTransfer`) | **P1** | `En Backlog` | Candidato Sprint 11+ | [Ver en P1](./01_prioridad_p1_alta.md#pb-004) |
| **PB-033** — Modelo de Inventario Parametrizable (Almacén Central vs Sucursal) | **P1** | `En Backlog` | Candidato Sprint 11+ | [Ver en P1](./01_prioridad_p1_alta.md#pb-033) |
| **PB-014** — Polimorfismo e Inyección Dinámica del Strategy Pattern en Kardex | **P2** | `En Backlog` | Deuda técnica Kardex | [Ver en P2](./02_prioridad_p2_media.md#pb-014) |
| **PB-111** — Módulo Independiente de Proveedores, Compras y Cuentas por Pagar | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-111) |

---

### `INI-03` — Eficiencia de Ingeniería Agéntica, Rendimiento, Capacidad y Resiliencia
> Optimización del proceso humano-agente, compactación de contexto/tokens, higiene de pruebas, explotación de PostgreSQL 19 y resiliencia arquitectónica.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-115** — Optimización Integral del Proceso IA-Humano: Compactación de Contexto/Tokens, Escaneo Profundo de Pruebas y Estrategia Agéntica (SDD/ODD, Antigravity y Modelos) | **P1** | `En Backlog` | **Sprint 11 (Bloque 4 — 3 Estudios)** | [Ver en P1](./01_prioridad_p1_alta.md#pb-115) |
| **PB-116** — Análisis de Explotación de Capacidades Nativas de PostgreSQL 19 (UUIDv7, Async I/O, Skip Scans, `REPACK`, `ON CONFLICT DO SELECT` y SQL/JSON `jsonb`) | **P1** | `En Backlog` | **Sprint 11+** | [Ver en P1](./01_prioridad_p1_alta.md#pb-116) |
| **PB-090** — Idempotencia Transversal (`Idempotency-Key`) en Caja, Inventario y Suscripciones | **P2** | `En Backlog` | Candidato Sprint 11+ | [Ver en P2](./02_prioridad_p2_media.md#pb-090) |
| **PB-006** — Desacoplamiento y Compatibilidad Multi-Motor SQL | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-006) |
| **PB-013** — Evolución a Modelo de Dominio Rico (`Rich Domain Model`) | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-013) |
| **PB-015** — Extracción de Generador de Secuencia Diaria de Órdenes (`SRP`) | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-015) |
| **PB-053** — Extracción del Motor Transversal de Autorizaciones (`core.authorization`) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-053) |
| **PB-112** — Motor Genérico de Automatización por Eventos (`ECA: Evento → Condición → Acción`) | **P3** | `En Backlog` | Futuro | [Ver en P3](./03_prioridad_p3_baja_futuro.md#pb-112) |

---

### `INI-04` — Presencia Digital SaaS, Inteligencia de Negocio y Cumplimiento Fiscal
> Presencia comercial pública (`tecton.work` Landing + SEO), analítica de rentabilidad, consolidación multi-sucursal y facturación electrónica oficial.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-119** — Landing Page Comercial y SEO Técnico para `tecton.work` (`modern-web-guidance` + Google Stitch) | **P1** | `Pendiente` | **Sprint 11 (Prioridad #4)** | [Ver en P1](./01_prioridad_p1_alta.md#pb-119) |
| **PB-024** — Panel de Analítica, Métricas de Negocio y Rentabilidad Neta (`modules.analytics`) | **P1** | `En Backlog` | Candidato Sprint 11+ | [Ver en P1](./01_prioridad_p1_alta.md#pb-024) |
| **PB-005** — Consolidación Financiera y Reportería Multi-Sucursal | **P1** | `En Backlog` | Futuro | [Ver en P1](./01_prioridad_p1_alta.md#pb-005) |
| **PB-007** — Facturación Electrónica Oficial | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-007) |
| **PB-064** — Separación de Dominios (`app.` vs raíz) y Aislamiento de Reputación Email | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-064) |
| **PB-065** — SEO Técnico (`sitemap.xml`, `robots.txt`) e Imagen `og:image` *(articulado con `PB-119`)* | **P2** | `En Backlog` | Sprint 11 (`PB-119`) | [Ver en P2](./02_prioridad_p2_media.md#pb-065) |
| **PB-066** — Analítica de Producto para Embudo de Onboarding | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-066) |
| **PB-067** — Gobernanza de Cookies, Banner Simétrico y Carga Diferida | **P2** | `En Backlog` | Futuro | [Ver en P2](./02_prioridad_p2_media.md#pb-067) |

---

### `INI-05` — Operación en Producción (`tecton.work`) y Comunicaciones Agnósticas
> Evolución post-`v1.0.0` sobre OCI: mensajería operativa vía Telegram Bot API (`ADR-0043`), hardening continuo y migración controlada de tenants.

| Hito / Feature | Prioridad | Estado | Planificación | Archivo |
| :--- | :---: | :--- | :--- | :--- |
| **PB-107** — Integración de Mensajería Operativa con Telegram Bot API (Canal Desacoplado de Alertas) | **P1** | `Spec Aprobada` | **Sprint 11 (Build `ADR-0043`)** | [Ver en P1](./01_prioridad_p1_alta.md#pb-107) |
| **PB-114** — Migración Única Controlada de Datos de Empresa (Staging $\rightarrow$ Producción) | **P2** | `En Backlog` | Post-GoLive | [Ver en P2](./02_prioridad_p2_media.md#pb-114) |
