---
title: "Sprint 9B — Pack de Prompts UX/UI para Google Stitch (Design System v3.1 60-30-10)"
category: "sprints"
sprint: 9
status: "active"
tags:
  - sprint-9b
  - ux-ui
  - google-stitch
  - design-system
  - gym
  - 60-30-10
last_updated: "2026-11-26"
---

# 🎨 Sprint 9B — Pack de Prompts para Google Stitch (`TASK-906B`)

> **Objetivo:** Generar y validar en **Google Stitch** las 4 pantallas estrella del vertical Gimnasio (`GYM`) respetando los **4 Temas Curados `60-30-10`** (`TASK-906A`), tipografía legible (`DM Sans`, cuerpo `14px`), 3 niveles perceptibles de elevación en contenedores (`canvas` $\rightarrow$ `surface` $\rightarrow$ `surface-muted`) y **Slide-Over Drawers** en lugar de modales sobrecargados.
> **Referencia de Arquitectura Congelada:** [`sprint_09_planning.md`](./sprint_09_planning.md) (Pasos 1 y 2 ✅).

---

## 🧩 Bloque Base de Tokens `60-30-10` (Intercambiable en cualquier Prompt)

Todos los prompts de abajo vienen pre-cargados con **Tecton Claro (Default)**. Si quieres probar cualquiera de las pantallas en otro de nuestros 4 temas en Google Stitch, sustituye el párrafo `Color Palette` por uno de estos:

- **Tecton Claro (Default):** Canvas `#EEF2F7`, Cards/Containers `#FFFFFF`, Muted Inset `#F3F6FA`, Borders `#D5DEE9`, Headings `#1E293B`, Body `#475569`, Brand 30% `#5D87FF` (hover `#4A77F5`, soft `#ECF2FF`), Accent 10% `#EA580C` (white text).
- **Tecton Oscuro (Default Dark):** Canvas `#141C2B`, Cards/Containers `#1E293B`, Muted Inset `#263449`, Borders `#334155`, Headings `#F1F5F9`, Body `#94A3B8`, Brand 30% `#5D87FF` (soft `rgba(93,135,255,0.18)`), Accent 10% `#F97316` (white text).
- **Forest Claro:** Canvas `#F4EAD5` (Butter Cream), Cards/Containers `#FCF8EE` (Warm Ivory), Muted Inset `#EFE2C8`, Borders `#DCCCA9`, Sidebar & Brand 30% `#1E3B2F` (Forest Green), Accent 10% `#B9382C` (Warm Terracotta Red, cream text `#FFFDF7`).
- **Forest Oscuro:** Canvas `#13201A`, Cards/Containers `#1C2E26`, Muted Inset `#243B31`, Borders `#2F4A3E`, Headings `#F4EAD5` (Butter Cream), Body `#B2C3B9`, Brand 30% `#4F9D7A`, Accent 10% `#DF5A49` (cream text `#FFFDF7`).

---

## 🖼️ Prompt 1 — POS Mostrador Gimnasio (Retail + Servicios) + Sidebar Vivo Push-Viewport (`100vh`)

```text
Design a modern desktop SaaS ERP web application screen (1440x900) in Spanish for a Gym & Fitness Point of Sale (POS) with a persistent Live Check-in Sidebar on the far right (push-viewport layout).

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral with 3 clear elevation levels: page canvas background #EEF2F7, elevated cards/panels/containers #FFFFFF with crisp 1px #D5DEE9 borders and subtle soft shadow, inset muted containers #F3F6FA with #E2E8F0 borders.
- 30% Structural Brand: Sky/Royal Blue #5D87FF (active nav highlight #ECF2FF with #325AD8 text, secondary buttons, tabs).
- 10% High-Contrast Accent: Vibrant Orange #EA580C (white text) reserved strictly for the primary checkout CTA button and live indicator dot.
- Typography: DM Sans, crisp and generously legible (14px body text, 13px labels, 12px badges minimum, tabular numbers for prices). Clean spacing, no clutter, rounded corners (10px cards, 8px buttons).

Layout (3 horizontal columns + slim topbar):
1. Left Slim Collapsed Navigation Rail (72px wide, #FFFFFF): brand icon "PowerFit Gym" at top, clean minimalist line icons for POS (active in #ECF2FF / #5D87FF), Recepción, Socios, Planes, Caja, Inventario, Finanzas.
2. Topbar (56px, #FFFFFF/92 with bottom border): Page title "Punto de Venta — Mostrador", branch selector pill "Sede Central", active shift badge "Turno Abierto · Caja 1", and a highlighted toggle button on the right "● Ingresos en Vivo" (active state) + user avatar.
3. Main Center Workspace (2-column POS split):
   - Left side (Catalog grid): Search bar ("Buscar plan, servicio o snack por nombre o código..."), clean category filter pills ("Todos", "Planes y Servicios", "Bebidas", "Suplementos", "Pase Diario"), and a clean 3-column grid of sellable cards showing subtle badge "Servicio" (soft blue) or "Stock: 18" (soft gray), item name, and bold price in "Bs" (e.g., "Mensualidad Full · Bs 220", "Pack 10 Clases Crossfit · Bs 180", "Pase Diario · Bs 25", "Agua Mineral 600ml · Bs 8", "Scoop Proteína Whey · Bs 15", "Bebida Isotónica · Bs 12"). NO restaurant concepts (no tables, no kitchen notes, no dine-in/delivery).
   - Right side of POS (Checkout Cart Panel, #FFFFFF card):
     * Top Member Selector box (#F3F6FA inset): selected member "Carlos Mendoza · CI 7845120" with small avatar, green badge "Plan activo (vence 30/11)" and button "Cambiar".
     * Line items list with quantity steppers (e.g., 1x Mensualidad Full Bs 220, 1x Agua Mineral Bs 8).
     * Payment method segmented pills ("Efectivo", "QR", "Tarjeta", "Transferencia") and subtle total breakdown (Subtotal, Descuento, Total Bs 228).
     * Large prominent 10% Accent Orange (#EA580C) primary button: "Cobrar Bs 228".
4. Far-Right Live Attendance Sidebar (320px wide, full 100vh push-viewport column, #FFFFFF surface with left border #D5DEE9):
   - Header: "Ingresos en Vivo" with pulsing orange/green live dot, small sound mute icon and close button.
   - TOP HERO CARD (prominent, latest check-in): Large circular photo of "Ana Rojas", bold name, large green status pill "ACCESO PERMITIDO", subtitle "QR Digital · Hace 12 seg", plan summary "Musculación Libre · 18 días restantes", and a clean link/button "Ver suscripción →".
   - BOTTOM SCROLLABLE LIST ("Últimos ingresos"): 4 compact 2-3 line cards on #F3F6FA / #FFFFFF with subtle status left-border:
     * "Luis Pérez · 17:42" — Amber badge "EN GRACIA · Vence mañana" (clickable)
     * "María Gómez · 17:39" — Green badge "OK · Pack Crossfit (6/10)"
     * "Jorge Morales · 17:35" — Red badge "DENEGADO · Plan vencido" with quick link "Renovar"
     * "Sofía Castro · 17:28" — Green badge "OK · Pase Diario"
```

---

## 🖼️ Prompt 2 — Terminal Kiosko de Auto-Marcación (`/gym/kiosk`)

```text
Design a clean, high-contrast full-screen Gym Self-Check-in Kiosk web interface (1440x900 desktop/tablet landscape) in Spanish. This screen is operated by a restricted kiosk user: NO sidebar, NO ERP navigation menu, NO sales or financial data anywhere.

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral: Canvas #EEF2F7, large elevated main panels #FFFFFF with #D5DEE9 borders, inset surfaces #F3F6FA.
- 30% Brand: #5D87FF (header accents, active input focus, scanner frame).
- 10% Accent: #EA580C (primary "Registrar Ingreso" button).
- Semantic status colors: Crisp Emerald Green (#059669 / soft #ECFDF5) for GRANTED, Amber (#D97706 / soft #FFFBEB) for EXPIRING/GRACE, Crimson Red (#DC2626 / soft #FEF2F2) for DENIED.
- Typography: DM Sans, extra-large scannable typography suitable to be read from 1 meter away at a gym entrance.

Layout:
- Minimal Top Header Bar (64px, #FFFFFF): Gym logo & name "PowerFit Gym · Sede Central" on the left; live digital clock "17:45" and subtle green connection badge "● En línea" on the right.
- Main Centered Split Container (2 balanced large cards with generous padding):
  1. Left Card ("Escanea tu Carnet QR o ingresa tu CI"):
     - Top section: Sleek 16:10 webcam viewfinder box with rounded corners, dark neutral camera preview placeholder, bright blue (#5D87FF) L-shaped corner scanner guides, and subtle helper text "Acerca el código QR de tu teléfono a la cámara".
     - Divider "— o ingresa tu número de CI —".
     - Large clean CI input field (`18px` font, placeholder "Ej. 7845120") with an optional compact touch numeric keypad (0–9, borrar) and a bold orange (#EA580C) button "Verificar Ingreso".
  2. Right Card (Dynamic Member Verification Result — show the GRANTED state as primary hero):
     - Soft green top banner (#ECFDF5 with #059669 accent): Checkmark icon + large bold title "¡Bienvenido, Carlos Mendoza!".
     - Large circular member photo (120px) centered with a subtle green ring.
     - Clean key-value info pills on #F3F6FA cards:
       * "Plan utilizado: Musculación Libre Mensual"
       * "Vigencia: Hasta el 15/12/2026 (19 días restantes)"
       * "Sucursal: Todas las sedes"
     - Subtle progress bar at the bottom of the card: "Volviendo a espera en 4s..."
     - At the very bottom outside the main card (subtle footer strip for reference): small status indicator badges showing the kiosk supports QR Digital, CI manual, and offline contingency mode.
```

---

## 🖼️ Prompt 3 — Directorio de Socios + Slide-Over Drawer de Ficha, Multi-Plan y Carnet QR

```text
Design a modern desktop SaaS CRM screen (1440x900) in Spanish for Gym Members ("Socios") featuring a clean directory table on the left and a sleek Right Slide-Over Drawer (540px wide) open over the page (NO cramped centered modal).

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral 3-level elevation: Canvas #EEF2F7, elevated cards/table/drawer #FFFFFF with #D5DEE9 borders, inset boxes #F3F6FA with #E2E8F0 borders.
- 30% Brand: #5D87FF (active tabs, links, secondary buttons, nav highlight #ECF2FF).
- 10% Accent: #EA580C (primary CTA "+ Nuevo Socio" and "Renovar en POS").
- Typography: DM Sans, minimum 14px body, 13px table cells and labels, clean spacious row height (56px rows).

Layout:
1. Background Page ("Gestión de Socios"):
   - Header: Title "Socios del Gimnasio", subtitle "Directorio de clientes, membresías activas y credenciales de acceso", primary orange CTA "+ Nuevo Socio".
   - 4 Compact KPI Cards in a row (#FFFFFF on #EEF2F7 canvas): "Socios Activos: 312", "Por Vencer (5 días): 14" (amber highlight), "Ingresos Hoy: 87", "Nuevos este Mes: 29".
   - Filter bar + clean Table Card (#FFFFFF): Search by CI/name/phone, filter pills ("Todos", "Activos", "Por vencer", "Vencidos", "Congelados"), table columns: Socio (avatar + name + CI), Estado (badge), Plan Principal, Vencimiento, Último Ingreso.
2. Open Right Slide-Over Drawer (540px wide, #FFFFFF with elevated left shadow and subtle backdrop dimming):
   - Sticky Drawer Header: Member avatar (56px), bold name "Carlos Mendoza", subtitle "CI 7845120 · +591 70123456", green pill "ACTIVO", close X button.
   - Quick Action Bar: Orange button "Renovar en POS", outlined green button "WhatsApp", outlined blue button "Registrar Ingreso".
   - Clean Underline Tabs: "Suscripciones (2)" [ACTIVE], "Carnet QR", "Asistencias", "Perfil Fitness".
   - Drawer Body (showing "Suscripciones" + compact QR card preview):
     * Section "Suscripciones Activas (Multi-Plan)":
       - Card 1 (#F3F6FA inset): "Musculación Libre Mensual" · Green badge "ACTIVA" · "01/11/2026 → 01/12/2026 (5 días restantes)" · Scope "Todas las sedes" · Inline compact buttons: "Congelar", "Ajustar inicio".
       - Card 2 (#F3F6FA inset): "Pack 10 Clases Crossfit" · Blue badge "SESIONES: 7 / 10" · "Horario: Lun–Vie 18:00–21:00" · Inline button "Ver historial".
     * Section "Carnet Digital de Acceso (QR)" (clean mini-preview card inside drawer):
       - White bordered card with crisp square QR code on the left, member name, gym brand "PowerFit Gym", credential status "QR Activo", and buttons "Descargar PNG", "Compartir WhatsApp" and subtle "Regenerar QR".
```

---

## 🖼️ Prompt 4 — Gestor de Planes de Suscripción + Slide-Over Drawer de Reglas y Disparadores `N:M`

```text
Design a modern desktop SaaS configuration screen (1440x900) in Spanish for Gym Subscription Plans ("Planes de Suscripción") with a clean card grid on the left and an open Right Slide-Over Drawer (560px wide) to create/edit a plan cleanly with progressive sections (NO overloaded multi-column modal).

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral 3-level elevation: Canvas #EEF2F7, elevated cards/drawer #FFFFFF with #D5DEE9 borders, inset config sections #F3F6FA with #E2E8F0 borders.
- 30% Brand: #5D87FF (active pills, toggles, section icons, secondary buttons).
- 10% Accent: #EA580C (primary CTA "+ Crear Plan" and drawer footer "Guardar Plan").
- Typography: DM Sans, generous readability (14px body/inputs, 13px form labels, 12px pills, spacious vertical rhythm).

Layout:
1. Background Page ("Planes y Reglas de Suscripción"):
   - Header: Title "Planes de Suscripción", subtitle "Configura vigencias, horarios, sedes y qué productos del POS activan cada plan", primary orange button "+ Crear Plan".
   - 2-column Grid of Plan Cards (#FFFFFF):
     * Card 1: "Musculación Libre Mensual" · Badges: "Duración: 30 días", "Todas las sedes", "Permite congelar (máx 15d)" · Footer: "Vinculado a 2 ítems POS" + "Editar".
     * Card 2: "Plan Matutino" · Badges: "Duración: 30 días", "Lun–Sáb · 06:00–14:00", "Sede Central" · Footer: "Vinculado a 1 ítem POS".
     * Card 3: "Pack 10 Clases Crossfit" · Badges: "Paquete: 10 sesiones", "Máx 1 ingreso/día", "Vigencia 60 días" · Footer: "Vinculado a 1 ítem POS".
     * Card 4: "Pase de Prueba 1 Día" · Badges: "Gratis · Alta de Cliente", "1 sesión" · Soft purple/blue badge "Disparador automático al registrar socio".
2. Open Right Slide-Over Drawer (560px wide, #FFFFFF with sticky header and sticky footer):
   - Sticky Header: "Editar Plan: Plan Matutino" + active toggle switch "Plan Activo".
   - Scrollable Body organized into 3 clean inset cards (#F3F6FA):
     * Section 1 — Identidad y Modalidad: Name input, segmented selector ("Por Duración" [active] | "Paquete de Sesiones"), duration input "30 días", branch scope pills ("Sede única" | "Todas las sedes" | "Elegir sedes").
     * Section 2 — Reglas de Asistencia y Congelamiento: Day-of-week circular toggle chips (L M X J V S [active], D [inactive]), Time window inputs ("06:00" a "14:00"), Max check-ins per day ("1" o "Ilimitado"), Toggle "Permitir congelamiento (Freeze)" + "Máx. 10 días".
     * Section 3 — Disparadores de Activación (N:M):
       - Toggle "Activar automáticamente al registrar nuevo socio (Pase de prueba)" (off).
       - Linked POS items chips: "🏷️ Servicio: Mensualidad Matutina (Bs 160) ×", "🎁 Combo: Matutina + Proteína ×".
       - Clean outlined blue action button: "+ Vincular ítem existente del POS" and subtle link "+ Crear nuevo servicio en Catálogo".
   - Sticky Footer (#FFFFFF with top border): Ghost button "Cancelar" on left, prominent Orange (#EA580C) button "Guardar Plan" on right.
```

---

## ✅ Protocolo de Retorno desde Google Stitch $\rightarrow$ Angular 22

Cuando iteres cada pantalla en Google Stitch:
1. Comparte aquí la **captura de pantalla** (y/o el HTML/Tailwind que exporte Stitch) de las pantallas que te convenzan.
2. Validamos detalles de UX (tamaño de fuente, espaciado, jerarquía `60-30-10`, contraste en claro y oscuro).
3. Al aprobarlas, abrimos la rama `feat/sprint-9b-gym` y traducimos los diseños fielmente a **Angular 22 Zoneless** usando nuestros tokens dinámicos (`styles.css` + `ThemeService v3.1`) y componentes reutilizables (`<app-drawer>`, `<app-card>`, `<app-button>`, `<app-badge>`).
