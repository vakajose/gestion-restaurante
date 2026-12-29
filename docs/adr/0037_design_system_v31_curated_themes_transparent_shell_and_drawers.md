---
title: "ADR-0037: Design System v3.1 — Temas Curados 60-30-10, Shell Transparente, Mini-Rail Etiquetado y Arquitectura Dual de Sidebars"
category: "adr"
tags:
  - adr
  - design-system
  - themes
  - ux-ui
  - stitch
  - angular
last_updated: "2026-11-27"
status: "accepted"
---

# ADR-0037: Design System v3.1 — Temas Curados `60-30-10`, Shell Transparente, Mini-Rail Etiquetado y Arquitectura Dual de Sidebars

## Contexto

Con el crecimiento multi-vertical del ERP (`RESTAURANT`, `GYM`, futuro `RETAIL`) y la auditoría UX/UI realizada con **Google Stitch** (`TASK-906A`/`TASK-906B`), se identificaron cuatro limitaciones del sistema visual v3.0 (`ADR-0014`):
1. La matriz de 30 combinaciones sueltas (`light/dark` × `3` superficies × `5` paletas) producía degradaciones de contraste (`PB-084`) y carecía de un color de acento (`10%`) verdaderamente contrastado para CTAs críticos.
2. El exceso de modales centrados sobrecargados y tipografías pequeñas afectaba la ergonomía operativa en flujos densos (POS, fichas de socios, reglas de planes).
3. El Topbar con barra sólida ocupaba espacio vertical visual innecesario y el modo colapsado *Mini-Rail* (`76px`) carecía de etiquetas breves debajo de los íconos.
4. La llegada del **Sidebar Vivo de Ingresos (`SSE`)** y de formularios laterales ricos exige distinguir formalmente entre **sidebars absolutos push-viewport** y **drawers relativos al contenedor**.

## Decisión

Se adopta **Design System v3.1** transversal a todo el ERP Angular (`frontend/`):

1. **Rediseño de `ThemeService` hacia Temas Curados `60-30-10` Extensibles (`html[data-theme="..."]` + `.dark`):**
   - Se sustituye la matriz de 30 combinaciones por un registro declarativo de **4 temas curados dinámicos** (2 familias × Claro/Oscuro), con **3 niveles perceptibles de elevación en todos los contenedores** (`--bg-canvas` $\rightarrow$ `--bg-surface` $\rightarrow$ `--bg-surface-muted` / `surface-inset`):
     - **Familia Tecton (Default):** `tecton-light` (Slate `#EEF2F7` / `#FFFFFF` / `#F3F6FA` + Azul `#5D87FF` + Acento Naranja `#EA580C`) y `tecton-dark` (basado en el dark azul suave actual `#141C2B` / `#1E293B` / `#263449` + Azul `#5D87FF` + Acento Naranja `#F97316`).
     - **Familia Forest (Alternativa):** `forest-light` (Butter Cream `#F4EAD5` / Marfil `#FCF8EE` / `#EFE2C8` + Forest Green `#1E3B2F` + Acento Rojo Terracota `#B9382C`) y `forest-dark` (Bosque suave `#13201A` / `#1C2E26` / `#243B31` + Títulos `#F4EAD5` + Verde `#4F9D7A` + Acento Terracota `#DF5A49`).
   - Agregar futuros temas (`#5..#N`) requiere únicamente un bloque CSS `html[data-theme="..."]` y una entrada en el catálogo de `ThemeService`.
   - En el Topbar coexisten dos controles: **`🎨 Selector de Temas`** (elige familia/tema y modo de colapso del sidebar) y **`🌙/☀️ Claro/Oscuro`** (alterna instantáneamente entre la variante clara y oscura de la familia activa).
   - Migración retrocompatible en `localStorage` (`app_ui_preferences` v3.0 $\rightarrow$ `tecton-light`/`tecton-dark`).

2. **Escala Tipográfica Legible y Micro-Animaciones (`DM Sans`):**
   - Escala mínima garantizada: `headline-lg` (`22px`), `headline-md` (`18px`), `title-md` (`15px`), `body-md`/`body-strong` (`14px`), `label-md` (`13px`) y `label-sm` (`12px` mínimo absoluto).
   - Transiciones estandarizadas: `120ms ease-out` (`state-change`) y `200ms cubic-bezier(0.2, 0, 0, 1)` (`surface-enter`), respetando `prefers-reduced-motion`.

3. **Shell Global Transparente, Perfil en Sidebar y Mini-Rail Etiquetado:**
   - **Topbar Transparente (`bg-transparent`, sin borde inferior):** elementos flotantes en cápsulas (`rounded-full bg-surface border border-border shadow-sm`) aplicados de forma coherente a todas las vistas; en el POS se retira el título `h1` del Topbar dejando solo `[☰]`, `[● Sucursal ▾]` y el badge contextual del turno.
   - **Perfil de usuario:** se conserva en la parte inferior izquierda del Sidebar (no se mueve al Topbar).
   - **Mini-Rail (`76px`) con etiqueta corta (`shortLabel`):** cada ítem colapsado renderiza icono (`20px`) + etiqueta breve inferior (`12px`, ej. *POS*, *Recepción*, *Socios*, *Planes*, *Caja*, *Stock*, *Finanzas*), manteniendo el modo expandido de 2 niveles (`270px`) y los flyouts laterales.
   - **Shell limpio para Kiosko (`/gym/kiosk`):** flag de ruta `data: { fullscreenShell: true }` que oculta Sidebar/Topbar/Footer ERP e incluye un botón discreto de **Cerrar sesión** en la vista Kiosko para permitir salida controlada del operador.

4. **Arquitectura Dual de Sidebars Derechos:**
   - **Sidebars Absolutos (Push-Viewport `100vh` a nivel de `AppComponent`):** desplazan Topbar, `<main>` y Footer. Son **mutuamente excluyentes** entre sí (`<app-product-tour>` y `<app-live-attendance-sidebar>` de `320px`).
   - **Sidebars Relativos al Contenedor (`<app-drawer>` dentro de `<main>`, debajo del Topbar):** `540px`–`560px`, cabecera y pie *sticky*, manteniendo accesible el Topbar transparente.
     - En modo **visualización**, el clic sobre otra fila/tarjeta de la lista actualiza el Drawer en vivo (sin cerrarlo).
     - En modo **edición (`isDirty`)**, intentar cambiar de elemento o cerrar el Drawer dispara confirmación explícita (*"¿Estás seguro? Perderás los cambios no guardados"*).

5. **Iconografía 100% Offline-First (`<app-icon>` SVG):**
   - Se prohíben dependencias de CDN externas (`Material Symbols` de Google Fonts). Todos los íconos de Stitch se mapean a trazos SVG locales en `<app-icon>`, reduciendo el uso de emojis en la interfaz en favor de iconografía uniforme.

## Consecuencias

### Positivas
- Consistencia estética transversal `60-30-10` heredada automáticamente por Restaurante, Gimnasio y futuros verticales sin reescribir pantallas legadas.
- Resolución estructural de `PB-084` mediante el 3.er nivel tonal (`surface-muted`) en claro y oscuro.
- Eliminación de modales pesados en flujos operativos (POS con panel derecho de 3 vistas *in-place* y Drawers relativos en Socios/Planes).

### Riesgos y Mitigaciones
- *Riesgo:* Regresión en selectores E2E o pruebas unitarias existentes del Shell/POS al limpiar el Topbar y rediseñar `ThemeService`.
- *Mitigación:* Preservar todos los `data-testid` existentes en `app.component.html`, `pos.component.html` y `theme-customizer.component.ts`, validando toda la suite Vitest y E2E Playwright POM de Restaurante.

## Documentos Relacionados

- [ADR-0014: TailwindAdmin v3.0 Dynamic Theme & UI Kit](./0014_tailwindadmin_v3_dynamic_theme_and_uikit.md)
- [ADR-0035: Sesión Segura HttpOnly y Salvaguardas Kiosko GYM](./0035_httponly_cookie_ram_session_offline_kiosk_safeguards.md)
- [Sprint 9B — Especificación Técnica](../project/sprints/sprint_09b_technical_spec.md)
- [Sprint 9B — Pack de Prompts Google Stitch](../project/sprints/sprint_09b_ux_stitch_prompts.md)
