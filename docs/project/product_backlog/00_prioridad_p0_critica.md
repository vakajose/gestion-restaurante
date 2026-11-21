---
title: "Product Backlog Vivo: Prioridad P0 (Máxima Prioridad / Crítica)"
category: "product-backlog"
priority: "P0"
tags:
  - backlog
  - p0
  - critical
  - tenant-lifecycle
  - security
last_updated: "2026-11-20"
status: "active"
---

# 🔴 Product Backlog Vivo — Prioridad P0 (Máxima Prioridad / Crítica)

> [!IMPORTANT]
> **Definición de Prioridad P0:** Requerimientos fundacionales sin los cuales la plataforma multi-tenant no puede operar comercialmente, o defectos bloqueantes de infraestructura/seguridad.  
> **Histórico Archivado:** Los ítems P0 completados en Sprints 1–6 (`PB-001`, `PB-002`, `PB-003`, `PB-017`, `PB-018`, `PB-019`, `PB-022`, `PB-023`, `PB-026`, `PB-041`) residen cerrados en [`docs/project/sprints/README.md`](../sprints/README.md).  
> ⬅️ **Navegación:** [Índice General del Backlog](./README.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P2](./02_prioridad_p2_media.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Ítems P0 Pendientes

| Identificador | Título | Categoría | Estado | Tareas Asociadas |
| :--- | :--- | :--- | :--- | :--- |
| **PB-068** | Desacoplamiento de Infraestructura Compartida (`Caddy`/`Dozzle`) vs Servicios de Producción en OCI | Infraestructura & DevOps | Planificado (Sprint 7) | `TASK-704` |
| **PB-082** | Acceso Transparente Sin Fricción de `tenant_slug` (Retrocompatible con Login Actual) | Auth, UX & Multi-Tenancy | Planificado (Sprint 7 — Co-Diseño) | `TASK-707` |

---

## Detalle Exhaustivo de Requerimientos P0 Pendientes

<a id="pb-068"></a>
### PB-068 [DEVOPS/INFRA] [ARQUITECTURA]: Desacoplamiento de Infraestructura Compartida (`Caddy`/`Dozzle`) vs Servicios de Producción en OCI
- **Categoría:** Infraestructura & DevOps / Aislamiento de Ambientes
- **Prioridad:** `P0 - Crítica`
- **Estado:** `Planificado en Sprint 7 (TASK-704)`
- **Contexto:** Actualmente `caddy` y `dozzle` (servicios compartidos agnósticos al ambiente en `vnic-vm1-apps`) residen dentro de `docker/docker-compose.prod.yml`. Al levantar la infraestructura base de la VM, se levantan inadvertidamente los contenedores de aplicación de producción (`restaurant-prod-backend`, `restaurant-prod-backoffice`, `restaurant-prod-erp`) antes del Go-Live oficial, consumiendo RAM y exponiendo procesos innecesarios.
- **Alcance Técnico:**
  1. Extraer `caddy` y `dozzle` a un `docker/docker-compose.infra.yml` independiente (red Docker externa compartida).
  2. Dejar `docker/docker-compose.prod.yml` exclusivamente con los servicios de aplicación de producción (`backend`, `backoffice`, `erp`), análogo a `docker/docker-compose.staging.yml`.
  3. Actualizar los runbooks y workflows de despliegue (`cd-staging.yml` / `cd-production.yml`) para operar con `docker-compose.infra.yml` separado.
- **Criterios de Aceptación:**
  - `staging` puede operar con `infra` (Caddy + Dozzle) sin que exista ningún contenedor `restaurant-prod-*` de aplicación corriendo.
  - El despliegue de producción (`cd-production.yml`) levanta únicamente la app de `prod` conectada a la red de `infra`.

---

<a id="pb-082"></a>
### PB-082 [AUTH/UX] [SEGURIDAD/ONBOARDING]: Acceso Transparente Sin Fricción de `tenant_slug` (Con Retrocompatibilidad Total)
- **Categoría:** Seguridad, Tenancy & Experiencia de Acceso
- **Prioridad:** `P0 - Crítica`
- **Criticidad:** `CRÍTICA / ALTA` *(Fricción directa de adopción: los usuarios finales de restaurantes/negocios no comprenden el concepto técnico de "slug")*
- **Estado:** `Planificado en Sprint 7 (TASK-707 — Co-Diseño Rápido)`
- **Contexto:** Actualmente el login exige ingresar `tenantIdentifier` (slug o NIT) junto con usuario y contraseña. Para un cajero o dueño de negocio, el término y uso del `slug` resulta técnico y confuso. Se debe hacer transparente el acceso al negocio manteniendo **100% de retrocompatibilidad** con `tenantIdentifier` y el flujo actual.
- **Opciones Arquitectónicas a Evaluar en Co-Diseño:**
  1. **Subdominios Wildcard (`<slug>.app.tudominio.com`):** Detección automática del tenant desde el `Host`, ocultando el campo en login (requiere DNS wildcard y TLS wildcard en Caddy).
  2. **Enlace Directo / QR + Vinculación Persistente del Equipo (`Terminal Binding`):** URL compartible por empresa (`/t/<slug>` o query param) y guardado local del tenant vinculado mostrando el **nombre comercial y logo del negocio** en el login, con opción discreta *"Cambiar de empresa"*.
  3. **Descubrimiento por Credencial / Email Único (`Tenant Discovery`):** Login sin campo de empresa cuando el usuario inicia con correo único global (o selector visual si pertenece a múltiples negocios), manteniendo `usuario + slug/NIT` como fallback retrocompatible.
- **Criterios de Aceptación:**
  - Un usuario final/cajero puede iniciar sesión en su negocio sin tener que conocer ni digitar un `slug` técnico.
  - El endpoint `POST /api/v1/auth/login` y los clientes/scripts existentes con `tenantIdentifier` siguen funcionando sin ruptura (retrocompatibilidad garantizada).
