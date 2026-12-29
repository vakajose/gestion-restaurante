---
title: "Product Backlog Vivo: Prioridad P0 (Máxima Prioridad / Crítica)"
category: "product-backlog"
priority: "P0"
tags:
  - backlog
  - p0
  - critical
last_updated: "2026-12-10"
status: "active"
---

# 🔴 Product Backlog Vivo — Prioridad P0 (Máxima Prioridad / Crítica)

> [!NOTE]
> **Definición de Prioridad P0:** Requerimientos fundacionales sin los cuales la plataforma multi-tenant no puede operar comercialmente, o defectos bloqueantes de infraestructura/seguridad.  
> **Estado Actual:** **1 Hito P0 activo (`PB-106` — Salida a Producción `Go-Live v1.0.0` en `tecton.work`).**
> - `PB-068` (Desacoplamiento `Caddy`/`Dozzle` en `docker/docker-compose.infra.yml`) fue verificado como completado desde Sprint 7 (`TASK-704`).
> - `PB-082` (Acceso avanzado sin `tenant_slug`) fue degradado a [**Prioridad P2**](./02_prioridad_p2_media.md#pb-082), al quedar cubierto el MVP operativo con `/t/:slug` y caché local del último negocio.
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P2](./02_prioridad_p2_media.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Ítems P0 Pendientes

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado | Planificación |
| :--- | :---: | :--- | :--- | :--- |
| **PB-106** | `INI-05` | Salida a Producción (`Go-Live v1.0.0` — `tecton.work`): Correo Transaccional Agnóstico en Backoffice, Hardening Same-Origin/CI-CD, Certificación Staging y Corte Release | `En Ejecución` | **Sprint 10 (Hilo E)** |

---

## Detalle de Hitos P0 Pendientes

<a id="pb-106"></a>
### PB-106 [`INI-05`] [RELEASE/INFRA/MAIL/QA]: Salida a Producción (`Go-Live v1.0.0` — `tecton.work`)
- **Iniciativa:** `INI-05` — Salida a Producción (`Go-Live v1.0.0`) y Comunicaciones Agnósticas
- **Prioridad:** `P0 - Crítica (Sprint 10 — Hilo E)`
- **Estado:** `En Ejecución (Prerrequisitos externos completados: tecton.work en Spaceship + Brevo)`
- **Alcance Acordado:**
  1. **Dominio y TLS Automático:** Dominio `tecton.work` (Spaceship) con registros `A` (`@`, `www`, `app`, `admin`, `api`, `logs`) hacia `VM 1` OCI (`129.80.29.124`) y TLS automático vía Caddy / Let's Encrypt (\$0). Sin buzón corporativo propio en MVP.
  2. **Motor Agnóstico de Correo Transaccional administrado en Backoffice:** Puerto desacoplado (`TransactionalMailPort`) configurable y testeable desde Backoffice (`platform_settings`), con adaptador inicial **Brevo** (plan gratuito 300 correos/día + SPF/DKIM/DMARC en `tecton.work`), habilitando flujos esenciales de recuperación de contraseña y bienvenida/verificación.
  3. **Hardening Técnico y Estabilidad 24/7:** Paridad same-origin de cookies `HttpOnly` en `Caddyfile.cloud` + `docker-compose.prod.yml`/`staging.yml`, `server.shutdown: graceful`, purga programada de `event_publication` y refresh tokens expirados, límites de RAM/permisos en contenedores, sincronización y healthcheck gate en `cd-production.yml`/`cd-staging.yml`, y pulido multi-vertical (`Tecton`) en frontends.
  4. **QA, Seguridad Delta, Monitoreo y Corte `v1.0.0`:** Auditoría de seguridad delta Sprint 9–10 (`V32`–`V48+`), certificación integral en Staging OCI con *Restore Drill* en `VM 2`, monitoreo externo 24/7 sobre `/actuator/health` y liberación GitFlow (`main` + tag `v1.0.0`).
- **Dependencias Bloqueantes de Sprint 10 antes del corte `v1.0.0`:**
  - `PB-105` Oleada 1 (`TASK-1025`–`TASK-1028` — Soft Delete / Eliminar Vendibles).
  - `PB-101` + `PB-102` (Caché de menús/RBAC + prueba de carga mínima en infraestructura OCI).
- **Fuera de `v1.0.0` (siguiente versión):** `TASK-1022` (distribución en nube de `tecton-kiosk-bridge`), Oleadas 2–3 de `PB-105`, buzón corporativo propio, `PB-100` (construcción Inventario Sprint 11) y `PB-098` (Service Worker PWA).
