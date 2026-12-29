---
title: "Product Backlog Vivo: Prioridad P0 (Máxima Prioridad / Crítica)"
category: "product-backlog"
priority: "P0"
tags:
  - backlog
  - p0
  - critical
  - sprint-11
last_updated: "2026-12-29"
status: "active"
---

# 🔴 Product Backlog Vivo — Prioridad P0 (Máxima Prioridad / Crítica)

> [!NOTE]
> **Definición de Prioridad P0:** Requerimientos inmediatos críticos para la adopción del primer cliente en producción (`v1.0.0` en `tecton.work`) o bloqueantes operativos/de marca.  
> **Histórico Archivado:** `PB-106` (Salida a Producción `Go-Live v1.0.0` en `tecton.work`) se cerró en **Sprint 10** ([`sprint_10_backlog.md`](../sprints/sprint_10_backlog.md)).  
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P2](./02_prioridad_p2_media.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Ítems P0 Pendientes

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado | Planificación |
| :--- | :---: | :--- | :--- | :--- |
| **PB-117** | `INI-01` | Rediseño de Wiki y Manuales para Usuario Final (Investigación de Estrategias + Formato Visual/Multimedia) | `En Curso` | **Sprint 11 (Prioridad #1)** |
| **PB-118** | `INI-01` | Identidad Visual y Branding Tecton (Logo #3 optimizado, Favicons multi-tamaño y aplicación en ERP/Backoffice) | `Pendiente` | **Sprint 11 (Prioridad #2)** |

---

## Detalle de Hitos P0 Pendientes

<a id="pb-117"></a>
### PB-117 [`INI-01`] [WIKI/UX/ONBOARDING]: Rediseño de Wiki y Manuales para Usuario Final
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P0 - Crítica (Capacitación inmediata con primer cliente)`
- **Estado:** `En Curso (Fase 1: Investigación de estrategias exitosas de documentación end-user)`
- **Contexto:** La Wiki In-App (`/help/wiki`) actual es funcional pero excesivamente textual y poco amigable para usuarios finales no técnicos durante capacitaciones.
- **Alcance Acordado:**
  1. **Estudio de Estrategias de Documentación End-User:** Investigar enfoques probados en productos modernos (ej. Diátaxis, VS Code Release Notes, Notion/Linear/Stripe/Intercom Help Centers) para elegir la estructura, tono y patrón visual óptimo (y luego estandarizarlo vía `/learn`).
  2. **Rediseño Prioritario de Flujos Principales:** Aplicar el estándar elegido a los flujos clave de capacitación del cliente (arranque/navegación, caja y POS, socios/recepción/kiosco, catálogo e inventario) incorporando recursos visuales/multimedia optimizados.

---

<a id="pb-118"></a>
### PB-118 [`INI-01`] [BRANDING/ASSETS/UX]: Identidad Visual y Branding Tecton (Logo #3 + Favicons)
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Experiencia Operativa y Capacitación de Clientes
- **Prioridad:** `P0 - Crítica (Inmediata — Sprint 11)`
- **Estado:** `Pendiente`
- **Alcance Acordado:**
  1. Procesar el archivo fuente del **Logo #3** desde `/tmp`: optimizar tamaño/peso (`WebP`/`PNG`/`SVG`), generar set completo de favicons (`favicon.ico`, `apple-touch-icon`, iconos PWA `192×192`/`512×512`).
  2. Configurar el logo y los favicons en **ERP (`frontend/`)** y **Backoffice (`backoffice-frontend/`)**, verificando contraste en modo claro/oscuro y carga rápida sin penalizar el bundle.
