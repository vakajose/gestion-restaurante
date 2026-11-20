---
title: "Sprint 8 Planning: Multi-Rubro Dinámico, Hardware Térmico ESC/POS, Guía Inicial, Wiki In-App y Auditoría OWASP Pre-Release"
category: "sprints"
sprint: 8
status: "planned"
tags:
  - sprints
  - planning
  - sprint-8
  - multi-vertical
  - hardware
  - onboarding
  - security
last_updated: "2026-11-20"
---

# 🏁 Sprint 8 Planning — Multi-Rubro Dinámico, Hardware Térmico, Guía Inicial, Wiki y Auditoría Pre-Release

> **Estado del Sprint:** `PLANIFICADO (Inicia al concluir Sprint 7)`  
> **Sprint Previo:** [`sprint_07_planning.md`](./sprint_07_planning.md)  
> **Objetivo del Sprint:** Capitalizar las bases desacopladas construidas en el Sprint 7 para habilitar la **Arquitectura Multi-Rubro Dinámica (`PB-072`, `PB-076`)**, conectar la **Impresión Directa Multiplataforma ESC/POS / WiFi / Bluetooth (`PB-008`)** sobre el motor de plantillas `PB-075`, entregar la **Guía Inicial Interactiva (`PB-049`)** y **Wiki In-App (`PB-062`)** sobre la experiencia definitiva, y certificar la **Auditoría Integral OWASP Top 10 (`PB-058`)** previa al nuevo release en Staging Nube y Producción.

---

## 📋 Mapa de Tareas Planificadas — Sprint 8 (`TASK-801`–`TASK-806`)

| Tarea | PB Origen | Prioridad | Dependencia Previa | Alcance Principal |
| :---: | :---: | :---: | :---: | :--- |
| **TASK-801** | `PB-072` | `P1 - Alta` | `TASK-708`, `TASK-710`, `TASK-712`, `TASK-714` | **Arquitectura Multi-Rubro Dinámica:** selector de rubro en alta (Backoffice y Self-Onboarding), plantillas predeterminadas por vertical (restaurante, tienda de ropa, farmacia, tienda de barrio, supermercado) y adaptadores dinámicos frontend/backend/BD. |
| **TASK-802** | `PB-076` | `P2 - Media` | `TASK-712`, `TASK-801` | **Cancelación, Devolución y Descarte Multi-Rubro:** generalizar el flujo de restaurante (*¿elaborado en cocina?*) hacia estrategias por rubro conectadas opcionalmente a `modules.inventory`. |
| **TASK-803** | `PB-008` | `P2 - Media` | `TASK-716` | **Impresión Directa Multiplataforma y Hardware Térmico:** soporte de anchos `58mm`/`80mm`, ESC/POS TCP/IP, WiFi y Bluetooth con invocación directa según plataforma consumiendo las plantillas de `PB-075`. |
| **TASK-804** | `PB-049` | `P1 - Alta` | `TASK-707`–`TASK-717` | **Guía Inicial Interactiva en Side Panel:** checklist persistente de hitos y subhitos (Catálogo $\rightarrow$ POS con verificación previa $\rightarrow$ Control de Caja $\rightarrow$ Finanzas/Arqueos) sobre la UI definitiva. |
| **TASK-805** | `PB-062` *(ex `TASK-639`)* | `P1 - Alta` | `TASK-707`–`TASK-717` | **Wiki / Manual Web Integrado en la Aplicación:** documentación navegable por módulo y rol dentro de ERP/Backoffice (evaluación previa de librería Markdown vs solución liviana). |
| **TASK-806** | `PB-058` *(ex `TASK-643`)* | `P1 - Alta` | `TASK-801`–`TASK-805` | **Auditoría Integral OWASP Top 10 y Regresión E2E Pre-Release:** escaneo DAST/SAST/Infraestructura, validación multi-tenant/IDOR/TLS y certificación completa antes de liberar a Staging Nube / Producción. |

> [!NOTE]
> Al iniciar el Sprint 8 se evaluará si incorporar ítems adicionales de escalamiento según prioridad comercial del momento (ej. `PB-004`/`PB-033` Inventario Multi-Sucursal, `PB-005`/`PB-024` BI Multi-Sucursal o el bloque Web/SEO/Cookies `PB-064`–`PB-067`).
