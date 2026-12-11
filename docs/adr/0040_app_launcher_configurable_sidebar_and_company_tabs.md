---
title: "ADR-0040: App Launcher (/apps), Sidebar Configurable de 1 Nivel, Módulo Temporal Activo y Empresa por Pestañas"
category: "adr"
tags:
  - adr
  - ux-ui
  - navigation
  - app-launcher
  - sidebar
  - stitch
  - rbac
last_updated: "2026-12-11"
status: "accepted"
---

# ADR-0040: App Launcher (`/apps`), Sidebar Configurable de 1 Nivel, Módulo Temporal Activo y Empresa por Pestañas

> **Hito de Backlog:** [`PB-108`](../project/product_backlog/01_prioridad_p1_alta.md#pb-108)  
> **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa  
> **Prerrequisito estratégico:** Preceder a [`PB-102`](../project/product_backlog/01_prioridad_p1_alta.md#pb-102) / [`PB-101`](../project/product_backlog/01_prioridad_p1_alta.md#pb-101) y articularse con [`PB-105`](../project/product_backlog/01_prioridad_p1_alta.md#pb-105) para estabilizar árbol de menú persistido (`vertical_profiles` / `system_programs`) y ubicar la **Papelera Centralizada** en `/company`.

---

## Contexto

Con el crecimiento multi-vertical (`RESTAURANT`, `GYM`, `RETAIL`), el menú lateral expandido superó las 20 entradas al desplegar sub-ítems redundantes que duplicaban las pestañas internas de `/catalog`, `/inventory` y `/company`–`/users`–`/settings`:
1. Clientes nuevos reportaron sobrecarga visual al aterrizar directo en una vista operativa rodeada de opciones secundarias.
2. En [`VerticalProfileCatalog.java`](../../backend/src/main/java/com/restaurant/app/modules/company/internal/VerticalProfileCatalog.java) existían 4 nombres de iconos fuera de `SOLAR_ICON_REGISTRY` (`chart-bar`, `box-archive`, `building`, `users`) que caían al icono genérico `'list'`, además de permisos inexistentes en la plantilla de Gimnasio (`finance:read`, `parameters:*`, `reporting:*`) que ocultaban módulos válidos a roles no-admin.

---

## Decisión

Se adopta un modelo de navegación calmada inspirado en **Odoo App Switcher / Android App Drawer**, basado en el Design System v3.1 (`ADR-0037`) y validado con prototipos HTML en Stitch (`tmp/menu/`):

### 1. Dos Niveles de Descubrimiento sin Sub-Árboles en Sidebar
1. **Sidebar Lateral Ultra-Limpio (1 solo nivel, cero acordeones):**
   - Muestra arriba el botón protagonista **`⊞ Aplicaciones`** (`/apps`).
   - Debajo lista un bloque breve de **Accesos Fijados** (máximo 6–8 ítems diarios por defecto según plantilla de rubro), conservando el toggle `[☰]` de Mini-Rail etiquetado (`76px`, `ADR-0037`) y abajo solo el perfil del usuario + cerrar sesión.
2. **Slot Temporal `"En uso ahora"` (Módulo Activo no Fijado):**
   - Si el usuario abre desde **`⊞ Aplicaciones`** un módulo que **no está fijado**, ese módulo entra suavemente (`slide + fade`, `180–200 ms`, respetando `prefers-reduced-motion`) en un slot destacado diferenciado bajo `⊞ Aplicaciones` (o compacto en Mini-Rail) con botón rápido de chincheta (`📌`) para fijarlo si lo desea.
   - Al navegar a una app fijada o regresar a `/apps`, el slot temporal sale suavemente del sidebar. Las apps fijadas mantienen transición fluida de estado activo/inactivo.
3. **Hub **`⊞ Aplicaciones` (`/apps`)**:**
   - Grilla limpia agrupada por categorías (`Operación Diaria`, `Gimnasio y Socios`, `Catálogo e Inventario`, `Finanzas y Reportes`, `Administración y Sistema`), filtrada dinámicamente por RBAC + programas efectivos (incluyendo `COACHES_MANAGEMENT`).
   - **Buscador instantáneo** que indexa módulos raíz y palabras clave de sub-pestañas (*roles, papelera, archivados, kardex, lotes, combos, categorías*) para abrir directo `/ruta?tab=...`.
   - Botón `📌 Fijar / Quitar` en cada tarjeta + botón `"Restaurar barra predeterminada"`; preferencia persistida en `localStorage` por **`tenantId + userId + verticalCode`**.
   - Aplicaciones independientes dentro de una misma categoría (`Parámetros del Sistema` vs `Plantillas y Comprobantes`) se muestran como **tarjetas separadas lado a lado** (nunca acordeones).

### 2. Enrutamiento Inteligente Post-Login
- Al autenticarse, si el rol + programas efectivos autorizan **exactamente 1 aplicación raíz** (ej. cajero exclusivo de POS o terminal Kiosco), redirige **directo** a esa pantalla.
- Si autorizan **2 o más aplicaciones**, la página de inicio es **`⊞ Aplicaciones` (`/apps`)**.

### 3. Consolidación de Empresa en Pestañas (`/company`)
- `/company` agrupa en un único viewport sin segundo nivel de sidebar (usando `NavigationRegistryService.getModuleTabs('/company')`) las vistas existentes más Papelera (`PB-105`):
  - **`Empresa`** | **`Sucursales`** | **`Personal`** | **`Roles y Privilegios`** | **`Papelera`** (`company:recycle_bin`)

### 4. Saneamiento Offline de Iconos, Permisos y Migración Flyway
- Toda la iconografía se renderiza exclusivamente vía `<app-icon>` (`SOLAR_ICON_REGISTRY`, cero CDN externos), añadiendo `'pin'` al registro local.
- Se corrigen todos los iconos rotos (`chart-square`, `box-minimalistic`, `buildings-2`, `users-group`) y permisos de Gimnasio (`finance:reports`..., `settings:read`/`settings:write`) en `VerticalProfileCatalog.java`, `ProgramRegistryService`, `menuBuilder.ts` y mediante migración Flyway sobre `system_programs` y `vertical_profiles`.
- Se agrega prueba automática de contrato verificando que 100% de iconos definidos en catálogo de menús existen en `SOLAR_ICON_REGISTRY`.

---

## Consecuencias

- **Positivas:** Primera impresión limpia sin fatiga visual en restaurantes y gimnasios; cero menús rotos por nombres de iconos/permisos; navegación directa dentro de cada módulo por pestañas y total personalización del operador sin alterar permisos RBAC.
- **Siguientes pasos relacionados:** Ejecutar construcción (`TASK-1049`, `TASK-1050`) junto con `TASK-1044` (Papelera en `/company` + RBAC `*:delete`), e inmediatamente después certificar [`PB-102`](../project/product_backlog/01_prioridad_p1_alta.md#pb-102) + [`PB-101`](../project/product_backlog/01_prioridad_p1_alta.md#pb-101) sobre el árbol definitivo.
