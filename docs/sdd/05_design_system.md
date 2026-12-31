---
title: "05. Sistema de Diseño v3 (v3.2) — Temas, Shell y UI Kit"
category: "sdd"
tags:
  - sdd
  - design-system
  - tailwindcss
  - ui-kit
  - solar-icons
  - dynamic-themes
last_updated: "2026-12-31"
status: "verified"
---

# 05. Sistema de Diseño v3 (v3.2) — Temas, Shell y UI Kit

> [!IMPORTANT]
> Especificación visual vigente del ERP: **8 temas curados `60-30-10`**, Topbar transparente con **chips contextuales**, **drawers en dos niveles**, escala de capas, iconografía offline y **UI Kit** en `frontend/src/app/shared/components/ui/`. Es de uso obligatorio en toda la interfaz: ver [design-governance.md](../../.agents/rules/design-governance.md). Origen: [ADR-0014](../adr/0014_tailwindadmin_v3_dynamic_theme_and_uikit.md) y [ADR-0037](../adr/0037_design_system_v31_curated_themes_transparent_shell_and_drawers.md).
> *(Para el sistema visual en React 19 del Backoffice SaaS con variables `--bo-*` y `darkMode: 'class'`, ver [04_backoffice_frontend_react_spec.md](../backoffice/sdd/04_backoffice_frontend_react_spec.md)).*

---

## 1. Identidad Visual y Principios de Diseño

1. **Jerarquía de Superficies y Cero Fatiga Visual (`OBS-UI-01`):** Separación clara entre el lienzo de fondo (`--bg-canvas`), superficies elevadas (`--bg-surface`) y barra lateral (`--bg-sidebar`), con bordes nítidos (`1px`, `--border-default`) y sombras multicapa (`--theme-shadow-md`).
2. **Motor de Temas en Caliente (`Zero-Reload`):** `ThemeService` cambia de tema mediante `html[data-theme]`, sin recargar.
3. **Escala Relativa y Accesibilidad (WCAG 2.2 AA):** Tipografía `DM Sans` en unidades `rem` y paleta de alto contraste reforzado para insignias (`<app-badge>`) en claro y oscuro.
4. **Iconografía Vectorial Offline-First:** Trazos SVG locales de **Solar Icons** (CC BY 4.0) y **Tabler Icons** (MIT) en `<app-icon>` (sin dependencias de CDN externo), junto a emojis gastronómicos en categorías/menús.

---

## 2. Tipografía y Radios de Borde

- **Fuente Principal:** `DM Sans, sans-serif` (pesos `400`, `500`, `600`, `700`).
  - `H1 - H6`: `font-semibold text-link dark:text-white`
  - `Body`: `text-sm text-bodytext dark:text-darklink`
  - `Card Title`: `text-lg font-semibold text-link dark:text-white`
- **Radios de Borde:** `rounded-sm` (`4px`), `rounded-md` (`7px`), `rounded-lg` (`10px`), `rounded-full` (`9999px`).

---

## 3. Temas Curados (`ThemeService` y `frontend/src/styles.css`)

```mermaid
flowchart LR
    UI["Topbar: selector de tema y Claro/Oscuro"] --> TS["ThemeService (Signals)<br/>activeThemeId, themeMode, sidebarCollapseMode"]
    TS --> LS["localStorage: app_ui_preferences"]
    TS --> ATTR["html: data-theme y clase dark"]
    ATTR --> CSS["Variables CSS<br/>--bg-canvas, --bg-surface, --color-primary"]
```

Tema por defecto: `tecton-light`. Los valores provienen de `styles.css`; si cambian allí, se actualiza esta tabla.

| Tema | `--bg-canvas` | `--bg-surface` | `--bg-surface-muted` | `--border-default` | `--text-heading` | `--text-body` | `--color-primary` | `--color-accent` |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Tecton Claro** (`tecton-light`) | `#eef2f7` | `#ffffff` | `#f3f6fa` | `#d5dee9` | `#1e293b` | `#475569` | `#5d87ff` | `#ea580c` |
| **Tecton Oscuro** (`tecton-dark`) | `#141c2b` | `#1e293b` | `#263449` | `#334155` | `#f1f5f9` | `#94a3b8` | `#5d87ff` | `#f97316` |
| **Forest Claro** (`forest-light`) | `#f4ead5` | `#fcf8ee` | `#efe2c8` | `#dccca9` | `#1b2e25` | `#485b51` | `#1e3b2f` | `#b9382c` |
| **Forest Oscuro** (`forest-dark`) | `#13201a` | `#1c2e26` | `#243b31` | `#2f4a3e` | `#f4ead5` | `#b2c3b9` | `#4f9d7a` | `#df5a49` |
| **Océano Claro** (`ocean-light`) | `#edf4f7` | `#ffffff` | `#e4eef3` | `#cbdce4` | `#132028` | `#516570` | `#0e7490` | `#ea580c` |
| **Océano Oscuro** (`ocean-dark`) | `#0f1b24` | `#172834` | `#12202a` | `#253d4f` | `#ebf6fa` | `#92b0c0` | `#22d3ee` | `#ea580c` |
| **Burdeos Claro** (`wine-light`) | `#f6f0f2` | `#ffffff` | `#efe5e8` | `#e0cfd4` | `#221419` | `#69535a` | `#881337` | `#d97706` |
| **Burdeos Oscuro** (`wine-dark`) | `#1c1216` | `#291b20` | `#211519` | `#422b33` | `#faf0f3` | `#ba9fa8` | `#fb7185` | `#d97706` |

Usar siempre las clases semánticas (`bg-canvas`, `bg-surface`, `bg-surface-muted`, `border-border`, `text-link`, `text-bodytext`, `text-primary`), nunca colores fijos. Los antiguos `data-surface` y `data-brand` están retirados.

---

## 4. Elevación y Escala Canónica de `z-index`

| Nivel | Clase Tailwind | `z-index` | Elementos Asignados |
| :--- | :--- | :---: | :--- |
| **Nivel 0: Contenido Base** | `z-0` / `z-10` | `0` – `10` | Tarjetas, tablas y contenido interno de `<main>` |
| **Nivel 1: Topbar Sticky** | `z-30` | `30` | `<header>` principal con `backdrop-blur` |
| **Nivel 2: Navegación y Popovers** | `z-40` / `z-50` | `40` – `50` | Backdrop móvil (`z-40`), Sidebar Drawer (`z-50`), Dropdown Sucursales, `<app-theme-customizer>`, `<app-context-help>`, `<app-emoji-picker>` |
| **Nivel 3: Modales de Negocio** | `z-[100]` | `100` | `<app-modal>`, `<app-image-cropper-modal>` y `<app-bottom-sheet>` |
| **Nivel 4: Modales Críticos** | `z-[200]` | `200` | `<app-inactivity-modal>` y `<app-product-tour>` |
| **Nivel 5: Portal de Notificaciones** | `z-[9999]` | `9999` | `<app-toast-portal>` (errores RFC 7807 visibles sobre cualquier modal) |

---

## 5. UI Kit (`frontend/src/app/shared/components/ui/index.ts`)

| # | Selector | Archivo / Ubicación | Rol y Contrato Principal |
| :---: | :--- | :--- | :--- |
| 1 | **`<app-icon>`** | `ui/icon/icon.component.ts` | Renderizador SVG offline de Solar Icons y Tabler Icons (`name`, `size`) |
| 2 | **`<app-page-wrapper>`** | `ui/page-wrapper/page-wrapper.component.ts` | Lienzo canónico (`max-w-[1536px]` o `fluid`), cabecera, breadcrumbs y slot `[pageActions]` |
| 3 | **`<app-button>` / `button[app-button]`** | `ui/button/button.component.ts` | Jerarquía semántica estricta (`primary`, `neutral`, `secondary`, `soft-primary`, `outline-primary`, `danger`, `soft-danger`, `success`, `ghost`) con `[loading]` |
| 4 | **`<app-badge>`** | `ui/badge/badge.component.ts` | Insignias (`soft` \| `solid` \| `outline`, `dot`) con contraste WCAG AA en claro y oscuro |
| 5 | **`<app-card>`** | `ui/card/card.component.ts` | Tarjeta elevada (`bg-surface`, `border-border`, `--theme-shadow-md`, slots `[cardHeaderActions]` y `[cardFooter]`) |
| 6 | **`<app-modal>`** | `ui/modal/modal.component.ts` | Diálogo accesible `z-[100]`, cierre `Escape`, banner `formErrorSummary` y footer estandarizado |
| 7 | **`<app-form-field>`** | `ui/form-field/form-field.component.ts` | Wrapper de controles con estado `.has-error` y mensaje inline |
| 8 | **`<app-toast-portal>`** | `ui/toast-portal/toast-portal.component.ts` | Portal global `z-[9999]` enlazado a `NotificationService` y `errorInterceptor` |
| 9 | **`<app-theme-customizer>`** | `ui/theme-customizer/theme-customizer.component.ts` | Selector de tema (4 familias) y modo de colapso del sidebar |
| 10 | **`<app-authorization-queue>`** | `ui/authorization-queue/authorization-queue.component.ts` | Cola presentacional pura de autorizaciones (`authorizations`, `viewMode`, `filterType`, `filterStatus`, outputs `approve`, `reject`, `requestPin`) |
| 11 | **`<app-image-cropper-modal>`** | `ui/image-cropper-modal/image-cropper-modal.component.ts` | Recortador nativo Canvas sin deps npm (`imageFile`, `aspectRatio` 4:3, `400x300` WebP, outputs `cropped`, `cancelled`) |
| 12 | **`<app-emoji-picker>`** | `ui/emoji-picker/emoji-picker.component.ts` | Selector popover nativo de emojis gastronómicos en 6 secciones y búsqueda (`selectedEmoji`, `disabled`, `emojiSelected`) |
| 13 | **`<app-context-help>`** | `ui/context-help/context-help.component.ts` | Botón `(?)` y popover con `impact` y `example` para parámetros del sistema (`help`, `paramName`) |
| 14 | **`<app-drawer>`** | `ui/drawer/drawer.component.ts` | Drawer relativo del módulo (`isOpen`, `title`, `subtitle`, `width`, `isDirty`, `hasFooter`, `closed`). Ver §8 |
| 15 | **`<app-module-context-chips>`** | `ui/module-context-chips/module-context-chips.component.ts` | Chips de navegación interna en el Topbar. Ver §7 |
| 16 | **`<app-table-pagination>`** | `ui/table-pagination/table-pagination.component.ts` | Paginación de tablas y grillas (`page`, `pageSize`, `totalItems`). Por debajo de `md` solo muestra anterior y siguiente, de 44px |
| 17 | **`<app-column-picker>`** | `ui/column-picker/column-picker.component.ts` | Selector de columnas visibles (`columns`, `visibleKeys`) |
| 18 | **`<app-searchable-select>`** | `ui/searchable-select/searchable-select.component.ts` | Desplegable con buscador (`options`, `value`) |
| 19 | **`<app-multi-select-chips>`** | `ui/multi-select-chips/multi-select-chips.component.ts` | Selección múltiple con chips (`options`, `selectedValues`) |
| 20 | **`<app-sellable-filter>`** | `ui/sellable-filter/sellable-filter.component.ts` | Búsqueda y filtro de vendibles por categoría y tipo |
| 21 | **`<app-step-section>`** | `ui/step-section/step-section.component.ts` | Paso colapsable con resumen para flujos guiados |
| 22 | **`<app-interactive-bar-chart>`** | `ui/bar-chart/interactive-bar-chart.component.ts` | Gráfico de barras interactivo (`data`, `series`) |
| 23 | **`<app-lifecycle-impact-modal>`** | `ui/lifecycle-impact-modal/lifecycle-impact-modal.component.ts` | Confirmación de archivo o baja con su impacto |
| 24 | **`<app-camera-capture-modal>`** | `ui/camera-capture-modal/camera-capture-modal.component.ts` | Captura de fotografía con la cámara |
| 25 | **`<app-live-attendance-sidebar>`** | `ui/live-attendance-sidebar/live-attendance-sidebar.component.ts` | Panel absoluto de accesos en vivo. Ver §8 |
| 26 | **`<app-open-shift-drawer>`** | `ui/open-shift-drawer/open-shift-drawer.component.ts` | Apertura de turno única |
| 27 | **`<app-pin-keypad>`** | `ui/pin-keypad/pin-keypad.component.ts` | PIN de supervisor, táctil y con teclado físico |
| 28 | **`appStackedRows`** y **`appStackedCell`** | `ui/stacked-rows/stacked-rows.directive.ts` | Directivas que muestran una tabla como filas apiladas en móvil. Ver §9 |
| 29 | **`<app-shift-status-badge>`** | `ui/shift-status-badge/` | Estado de un turno, con el mismo nombre y color en todas las pantallas |
| 30 | **`<app-shift-history>`** | `ui/shift-history/` | Historial de un turno: hecho, autor, fecha y motivo |

*Componente móvil complementario en `shared/components/bottom-sheet/`:* **`<app-bottom-sheet>`** (`isOpen`, `title`, `maxHeight`, `dismissible`, swipe-down táctil).

---

## 6. Shell Colapsable, Breakpoints y Ergonomía Táctil (`ADR-0012`)

```mermaid
stateDiagram-v2
    [*] --> DesktopExpanded: ">= 1024px (lg)"
    [*] --> MobileClosed: "< 1024px"
    DesktopExpanded --> DesktopMiniRail: "Clic ☰ (mini-rail: 76px)"
    DesktopMiniRail --> DesktopExpanded: "Clic ☰"
    DesktopExpanded --> DesktopFullHidden: "Clic ☰ (full-hide: 0px)"
    DesktopFullHidden --> DesktopExpanded: "Clic ☰"
    MobileClosed --> MobileDrawerOpen: "Clic ☰ Topbar (Drawer z-50)"
    MobileDrawerOpen --> MobileClosed: "Backdrop / Escape / Navegar"
```

- **Breakpoints:** `xs` (`<640px`), `sm` (`640–767px`), `md` (`768–1023px`), `lg` (`1024–1279px`: split POS 65%/35%), `xl` (`>=1280px`).
- **Pautas Táctiles (WCAG 2.2):** Target mínimo $44 \times 44\text{ px}$ (`min-h-[44px] min-w-[44px]`), zona inferior del pulgar en móvil (`pb-[env(safe-area-inset-bottom,12px)]`).

---

## 7. Topbar Contextual Adaptativo y `<app-module-context-chips>` (v3.2 · `TASK-1080`)

A partir de v3.2, toda aplicación con navegación interna por pestañas proyecta sus pestañas al **centro del Topbar transparente global** (`AppComponent`) a través de `TopbarContextService` y `<app-module-context-chips>`:

- **Arquitectura de 3 Zonas en el Topbar:**
  - **Izquierda:** Botón menú (`36×36`), botón **Volver a Aplicaciones** (`← Aplicaciones` amplio sin pestañas; colapsado a flecha circular `36×36` cuando existen pestañas en el Topbar), **Sucursal activa** (siempre legible) e **Indicador de Caja** (`Turno Abierto` / `Caja Cerrada`) **visible exclusivamente en `/pos` y `/cash-control`**.
  - **Centro:** `<app-module-context-chips>` con altura uniforme `h-8` (`32px`) para pestañas de nivel 1, botón `← Volver a ...` y píldora de subnivel/extensión activa (badges `h-5`), con scroll horizontal sin barras visibles (`.no-scrollbar`) y transiciones `@starting-style` respetando `prefers-reduced-motion`.
  - **Derecha:** **Tour Guiado**, Selector de temas (`36×36`), Claro/Oscuro (`36×36`) y **Accesos** (renombrado desde *En Vivo*, visible solo con recurso/permiso `ACCESS_RECEPTION`/`ACCESS_KIOSK`).
- **Colapso Adaptativo por Densidad (`TopbarDensityTier`):**
  - `none` (`0` pestañas): textos `Tour Guiado` y `Accesos` visibles desde `md` (`>=768px`).
  - `moderate` (`1–3` pestañas o extensión activa): textos visibles desde `xl` (`>=1280px`), ícono circular debajo.
  - `dense` (`4–5` pestañas: Inventario, Empresa, Personal, Finanzas): textos visibles desde `2xl` (`>=1536px`), ícono circular debajo.
  - `ultra` (`6+` pestañas: Catálogo): íconos circulares compactos (`36×36`) para maximizar el aire de las pestañas centradas.
- **Módulos estandarizados:** `/inventory`, `/catalog`, `/cash-control`, `/company`, `/staff`, `/finance` y `/scheduling` (fallback automático inline en tests unitarios aislados cuando `AppComponent` no está montado).
- **Subniveles:** al abrir un registro o flujo, `activeExtension` contrae las opciones y muestra `← Volver a … | lo abierto [estado]`. No se añade otro botón de volver ni un título que lo repita.

---

## 8. Drawers en dos niveles y modales

| Nivel | Cuándo | Comportamiento | Implementación |
| :--- | :--- | :--- | :--- |
| **Relativo** (por defecto) | Formularios, detalles y flujos guiados de un módulo | Empuja el contenido bajo el Topbar, sin fondo oscuro. Con cambios sin guardar, pide confirmación al salir | `<app-drawer pageDrawer>`: `md` `400px` (`460px` en `xl`) y `lg` `440px` (`500px` en `xl`) |
| **Absoluto** (caso especial) | Paneles que acompañan a toda la aplicación | Altura completa, desplaza Topbar y contenido. Solo uno abierto a la vez | `<app-product-tour>` y `<app-live-attendance-sidebar>`, montados en `AppComponent` |
| **Modal** | Decisiones críticas: cierres, anulaciones, archivo, pagos | Bloquea la pantalla | `<app-modal>` |

- En pantallas menores a `lg` (`1024px`) el drawer relativo se superpone.
- Si el contenido no cabe en `lg` (por ejemplo, una tabla ancha), se usa una vista completa dentro del módulo, no un drawer absoluto.
- Estos anchos sustituyen a los `540–560px` previstos inicialmente en ADR-0037.

---

## 9. Tablas en móvil: filas apiladas (`TASK-1135`)

Por debajo de `md` (`768px`) una tabla se muestra como filas apiladas. Es la misma tabla: no se duplica el marcado ni se pierde su significado para lectores de pantalla.

```html
<table appStackedRows>
  <tr role="row">
    <td appStackedCell="title">Ana Rojas</td>
    <td appStackedCell="status">En revisión</td>
    <td appStackedCell="value" stackedLabel="Ventas">Bs. 3.480,00</td>
  </tr>
</table>
```

| Zona | Uso | Posición en móvil |
| :--- | :--- | :--- |
| `title` | Qué es el registro | Arriba a la izquierda, destacado |
| `status` | Estado o importe principal | Arriba a la derecha |
| `meta` | Fecha u otro dato secundario | Segunda línea |
| `value` | Datos con `stackedLabel` | Dos columnas, con su nombre |
| `action` | Botones | Abajo, a todo el ancho y de 44px. Se oculta si no hay botones |

- Los estilos están en `.stacked-rows` (`styles.css`) y usan los tokens de los temas.
- **Aplicado en:** Ventas y Pedidos, Gastos, Mis Turnos y el detalle de una venta. Las tablas de Finanzas lo recibirán al reconstruirse; el resto, al trabajar en su módulo.
