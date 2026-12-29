---
title: "Bitácora Dinámica de Observaciones, Hallazgos y Mejoras"
category: "feedback"
status: "active"
last_updated: "2026-12-08"
tags:
  - observations
  - bugs
  - feedback
  - triage
  - backlog-inbox
---

# 📥 Bitácora Dinámica de Observaciones, Hallazgos y Mejoras

> [!NOTE]
> **Estado del Inbox (`0` observaciones pendientes):**
> - **Ronda 1 (`OBS-001`–`OBS-012`) y Ronda 2 (`OBS-013`–`OBS-023`):** Cerradas y trazadas en [`sprint_06_backlog.md`](./project/sprints/sprint_06_backlog.md) (salvo el estudio Post-MVP de inventario en `TASK-636`, articulado con `PB-071`).
> - **Ronda 3 (`OBS-024`–`OBS-030`):** Depuradas y volcadas íntegramente al **Product Backlog** (`PB-069`–`PB-074` y `PB-081`) en [`docs/project/product_backlog/`](./project/product_backlog/README.md).
> - **Ronda 4 (`OBS-031`–`OBS-036`, activa):** Hallazgos de pruebas `testing-local` Sprint 10 para próxima iteración de análisis y diseño interactivo.

---

## 🆕 Ronda 4 — Hallazgos QA / UAT Sprint 10 (Pendientes para Próxima Iteración)

### [OBS-031] Plantillas de Reportes/Tickets con Formato Real de Producción
- **Fecha:** 2026-12-08
- **Módulo / Ruta:** Reportería y Comprobantes (`/settings/reporting`, `/reports`)
- **Tipo:** `MEJORA`
- **Severidad:** `MEDIA`
- **Estado:** `RESUELTO (TASK-1020, TASK-1023, BUG-1012)`
- **Descripción:** Ajustar plantillas de comprobantes/impresión para uso real de producción (actualmente genéricas/tipo mock).

### [OBS-032] Flujo Integrado Clientes + Suscripciones + POS (Sidepanel, Ventas Pendientes/Carrito y Cobro Obligatorio)
- **Fecha:** 2026-12-08
- **Módulo / Ruta:** Clientes (`/customers`), Recepción (`/subscriptions/reception`), POS (`/pos`)
- **Tipo:** `CAMBIO`
- **Severidad:** `ALTA`
- **Estado:** `RESUELTO (Bloque 2 - TASK-1011, TASK-1012, TASK-1014)`
- **Descripción:**
  - Al crear cliente nuevo permitir asignar plan de suscripción de inmediato, enviar a venta POS o añadir a carrito/venta encolada pendiente.
  - En Suscripciones reemplazar dropdowns simples de cliente y plan por buscadores escalables, abrir asignación en sidepanel secundario con fecha de inicio dinámica según vigencia previa, y exigir cobro POS confirmado antes de confirmar la suscripción (asignar sin cobrar solo bajo privilegio y autorización de administrador).

### [OBS-033] Agente Windows Kiosco (`tecton-kiosk-bridge.exe`) — Visibilidad Hardware, Captura Completa y Diagnóstico End-to-End
- **Fecha:** 2026-12-08
- **Módulo / Ruta:** Kiosco (`/subscriptions/kiosk`) + `tools/kiosk-input-bridge`
- **Tipo:** `BUG` / `MEJORA`
- **Severidad:** `ALTA`
- **Estado:** `RESUELTO (Bloque 1 - TASK-1010)`
- **Descripción:**
  - Mostrar lista identificable de hardware HID disponible para emparejar/cambiar al vuelo (ej. intercambiar teclado USB vs teclado laptop).
  - Mini ventana de diagnóstico en vivo en el agente mostrando dispositivo activo y buffer capturado.
  - Habilitar captura de todo teclado imprimible estándar (sin depender de numpad y aceptando teclas con o sin Shift; la app web filtra si solo acepta dígitos en campos numéricos).
  - Revisar binding WebSocket `HttpListener` (`/ws/` vs `/ws`) y logs de diagnóstico visibles en desarrollo/Dozzle.

### [OBS-034] Error Spring Security en Dispatch Async SSE y Reúso Concurrente de Refresh Token en Backoffice
- **Fecha:** 2026-12-08
- **Módulo / Ruta:** Backend `SecurityConfig` (`SseEmitter` `/api/v1/access-control/live-stream`) y Backoffice `PlatformAuthService`
- **Tipo:** `BUG`
- **Severidad:** `ALTA`
- **Estado:** `RESUELTO (Bloque 1 - TASK-1010)`
- **Descripción:**
  - Permitir `DispatcherType.ASYNC` y `DispatcherType.ERROR` en `SecurityConfig` para evitar `AuthorizationDeniedException` cuando cierra/expira `SseEmitter` ya comprometido.
  - Serializar/deduplicar en Backoffice llamadas concurrentes a `/api/v1/backoffice/auth/refresh` (evitar falso positivo de reúso de refresh token ante 401 simultáneos).

### [OBS-035] Planes de Suscripción — Lenguaje de Usuario ("Reglas de Asignación Automática") y Creación Inline de Servicio Equivalente
- **Fecha:** 2026-12-08
- **Módulo / Ruta:** Planes de Suscripción (`/subscriptions/plans`) + Catálogo (`/catalog`)
- **Tipo:** `UI/UX` / `MEJORA`
- **Severidad:** `ALTA`
- **Estado:** `RESUELTO (Bloque 2 - TASK-1013)`
- **Descripción:** Renombrar "Disparadores automáticos" a "Reglas de Asignación Automática", reemplazar selector simple de catálogo por buscador escalable y embeber creación inline resumida del servicio equivalente para crear ambos en conjunto.

### [OBS-036] Planes de Suscripción — Configuraciones Avanzadas de Negocio
- **Fecha:** 2026-12-08
- **Módulo / Ruta:** Planes de Suscripción (`/subscriptions/plans`)
- **Tipo:** `MEJORA`
- **Severidad:** `MEDIA`
- **Estado:** `RESUELTO (Bloque 2 - TASK-1013)`
- **Descripción:** Ampliar reglas configurables por plan más allá de sesiones y duración (se desglosará en co-diseño al abordar el punto).

---

## 📋 Plantilla para Nuevas Observaciones (Próximo Ciclo UAT)

```markdown
### [OBS-XXX] Título conciso del hallazgo o cambio solicitado
- **Fecha:** YYYY-MM-DD
- **Módulo / Ruta:** (ej. POS `/pos`, Finanzas `/finance`, Catálogo `/catalog/menus`)
- **Tipo:** `BUG` | `UI/UX` | `MEJORA` | `CAMBIO`
- **Severidad:** `CRÍTICA` | `ALTA` | `MEDIA` | `BAJA`
- **Estado:** `PENDIENTE`
- **Comportamiento Actual:**
  - ...
- **Comportamiento Esperado:**
  - ...
```
