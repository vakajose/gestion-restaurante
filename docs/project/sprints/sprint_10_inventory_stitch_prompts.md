---
title: "Sprint 10 / PB-100 — Pack Maestro de Prompts UX/UI para Google Stitch (Inventario Estandarizado, Catálogo Vendibles y Reportería)"
category: "sprints"
sprint: 10
status: "active"
tags:
  - sprint-10
  - pb-100
  - inventory
  - ux-ui
  - google-stitch
  - design-system
  - 60-30-10
last_updated: "2026-12-29"
---

# 🎨 Pack Maestro de Prompts para Google Stitch — Inventario Estandarizado (`PB-100` / `ADR-0044`)

> **Estado Final Aprobado (`v2`):** Diseño alineado y **100% implementado** en proyecto Stitch `PowerFit Gym POS & Attendance` (`16813916984018249661`) con **4 pestañas operativas** (`Stock y Artículos`, `Compras y Lotes`, `Conteo Físico`, `Kardex y Bajas`), **3 extensiones enfocadas con píldoras flotantes animadas** (`Importador .xlsx`, `Historial de Recepciones`, `Historial de Conteos`), **Catálogo Comercial limpio (6 pestañas sin Materias Primas)** y **3 reportes interactivos de Inventario**.

## ✅ Artefactos Aprobados en Google Stitch (`16813916984018249661`)

| # | Nodo Stitch | Pantalla Aprobada | Implementación ERP |
| :---: | :--- | :--- | :--- |
| 1 | `node_6171557923266925974` | `Stock y Artículos` | `inventory-stock-tab.component.ts` |
| 2 | `node_15495394009089629682` | `Alta Inicial y Carga Masiva (.xlsx)` | `inventory-bulk-onboarding.component.ts` |
| 3 | `node_17297085402809947689` | `Compras y Lotes` | `inventory-purchases-tab.component.ts` |
| 4 | `node_6218241562210652067` | `Conteo Físico` | `inventory-counts-tab.component.ts` |
| 5 | `node_6423537990712563904` | `Kardex y Bajas Operativas` | `inventory-kardex-tab.component.ts` |
| 6 | `node_1347511379733553029` | `Catálogo Comercial (6 pestañas)` | `catalog.component.{ts,html}` |
| 7 | `node_3525554093459805473` | `Centro de Reportería — Inventario y Lotes` | `reports.component.ts` |

> **Objetivo:** Diseñar en **Google Stitch** las **6 pantallas y flujos clave** de la Redefinición de Inventario ([`ADR-0044`](../../adr/0044_standardized_inventory_categories_lots_packaging_and_ledger.md)), equilibrando **facilidad inmediata** para clientes simples y **precisión/legibilidad total** en operaciones densas (cuadrículas masivas con borrador local, presentaciones `Caja × N`, lotes/vencimientos `FEFO`, bajas de insumos operativos como carbón/magnesio, integración limpia con el Drawer de Vendibles en Catálogo y reportería dual de costos).

---

## 🗺️ Mapa de Cobertura: Casos de Uso $\leftrightarrow$ Prompts de Stitch

| Prompt | Pantalla / Flujo a Generar en Stitch | Casos de Uso Cubiertos |
| :---: | :--- | :--- |
| **Prompt 1** | **Tablero Principal de Stock + Árbol de Categorías + Drawer de Artículo Maestro y Presentaciones** | `UC-INV-01`, `UC-INV-02`, `UC-INV-08` |
| **Prompt 2** | **Alta Inicial y Carga Masiva en Cuadrícula Tipo Excel (Plantilla `.xlsx` + Escáner + Borrador Local)** | `UC-INV-03` |
| **Prompt 3** | **Recepción de Compras y Lotes (Conmutador Carga Rápida vs Compra Formal con `Caja × N` y Caducidad)** | `UC-INV-04` |
| **Prompt 4** | **Conteo Físico Ágil con Escáner + Drawer de Altas/Bajas Tipificadas (Consumo Operativo, Merma, Vencimiento)** | `UC-INV-06`, `UC-INV-07` |
| **Prompt 5** | **Catálogo Comercial (`/catalog` sin pestaña legacy Materias Primas) + Drawer de Vendible Paso 2 Renovado** | `UC-INV-02`, `UC-INV-05` *(Integración POS/BOM)* |
| **Prompt 6** | **Centro de Reportería Consolidada de Inventario en `/reports` (Stock Valorizado, Lotes/Costos y Movimientos)** | `UC-INV-09` |

---

## 🧩 Bloque Intercambiable de Paletas `60-30-10` (Design System v3.1)

Todos los prompts vienen listos con **Tecton Claro (Default)**. Para generar variantes en Stitch, reemplaza el bloque `Design System & 60-30-10 Color Palette` por cualquiera de estos:

- **Tecton Claro (Default):** Canvas `#EEF2F7`, Cards/Surfaces `#FFFFFF`, Muted Inset `#F3F6FA`, Borders `#D5DEE9`, Headings `#1E293B`, Body `#475569`, Brand 30% `#5D87FF` (soft `#ECF2FF`, text `#325AD8`), Accent 10% `#EA580C` (white text).
- **Tecton Oscuro:** Canvas `#141C2B`, Cards/Surfaces `#1E293B`, Muted Inset `#263449`, Borders `#334155`, Headings `#F1F5F9`, Body `#94A3B8`, Brand 30% `#5D87FF` (soft `rgba(93,135,255,0.18)`), Accent 10% `#F97316` (white text).
- **Forest Claro:** Canvas `#F4EAD5`, Cards/Surfaces `#FCF8EE`, Muted Inset `#EFE2C8`, Borders `#DCCCA9`, Sidebar & Brand 30% `#1E3B2F`, Accent 10% `#B9382C` (text `#FFFDF7`).
- **Forest Oscuro:** Canvas `#13201A`, Cards/Surfaces `#1C2E26`, Muted Inset `#243B31`, Borders `#2F4A3E`, Headings `#F4EAD5`, Body `#B2C3B9`, Brand 30% `#4F9D7A`, Accent 10% `#DF5A49` (text `#FFFDF7`).

---

## 🖼️ Prompt 1 — Tablero Principal de Inventario + Árbol de Categorías + Drawer de Artículo Maestro (`UC-INV-01`, `UC-INV-02`, `UC-INV-08`)

```text
Design a modern desktop SaaS ERP web application screen (1440x900) in Spanish for a Standardized Multi-Industry Inventory Module ("Inventario y Almacén") shown for a Gym & Retail Fitness business, featuring a collapsible hierarchical Category Tree on the left, a high-clarity Stock Table in the center, and an open Right Slide-Over Drawer (560px wide) to create/edit a Master Inventory Item (NO centered modal).

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral with 3 clear elevation levels: page canvas #EEF2F7, elevated cards/panels/drawer #FFFFFF with crisp 1px #D5DEE9 borders and soft shadow, inset muted sections #F3F6FA with #E2E8F0 borders.
- 30% Structural Brand: Royal Sky Blue #5D87FF (active navigation #ECF2FF with #325AD8 text, active tabs, tree selection, secondary buttons).
- 10% High-Contrast Accent: Vibrant Orange #EA580C (white text) reserved strictly for primary CTAs ("+ Nuevo Artículo" and "Guardar Artículo").
- Semantic status badges: Emerald (#059669 / #ECFDF5) for Optimal Stock, Amber (#D97706 / #FFFBEB) for Low Stock or Expiring Soon, Crimson (#DC2626 / #FEF2F2) for Out of Stock or Expired Lot.
- Typography: DM Sans, crisp legibility (14px body, 13px table cells/labels, 12px badges minimum, tabular numbers for quantities and currency in "Bs"). Minimalist line icons only.

Layout:
1. Left Slim Collapsed Navigation Rail (76px wide, #FFFFFF): Icons with short labels below: Aplicaciones, POS, Recepción, Socios, Catálogo, Inventario [ACTIVE in #ECF2FF / #5D87FF], Finanzas, Reportes.
2. Transparent Topbar with floating white pills: Sidebar toggle, active module tabs ("Stock y Artículos" [ACTIVE], "Carga Masiva", "Compras y Lotes", "Conteo y Ajustes", "Kardex"), and branch pill on the right.
3. Page Header & 4 KPI Cards Row:
   - Header actions on right: Outlined buttons "Carga Masiva (.xlsx)", "Recibir Compra", "Registrar Baja / Ajuste", and primary Orange (#EA580C) CTA "+ Nuevo Artículo".
   - 4 Compact KPI Cards (#FFFFFF): "Artículos Activos: 148", "Valor Total Stock (WAC): Bs 42,860.00", "Stock Bajo / Agotado: 6" (amber accent), "Lotes por Vencer (30d): 3" (amber/red accent).
4. Main Workspace Split (Collapsible Tree + Stock Table):
   - Left Collapsible Category Tree Card (240px wide, #FFFFFF, header "Categorías" with "+ Categoría" and collapse icon, structured like an accounting chart of accounts):
     * "Todas las categorías (148)"
     * "▾ 10 · Mercadería Reventa" -> "10.01 · Suplementos (42)" [SELECTED in #ECF2FF], "10.02 · Bebidas (28)", "10.03 · Accesorios (19)"
     * "▸ 20 · Insumos y Empaques (35)"
     * "▸ 30 · Suministros Operativos (24)" (e.g., limpieza, magnesio)
   - Center Stock Table Card (#FFFFFF):
     * Filter bar: Search input ("Buscar por nombre, SKU o escanear código de barras..."), Nature filter chips ("Todos", "Mercadería", "Insumos", "Empaques", "Suministros Operativos"), quick alert toggle "Con alertas".
     * Columns & sample rows:
       - "Whey Protein Gold 2lb · SKU: SUP-0012 · EAN 777019283" | Badge "Mercadería" | Stock: "28 UND" | Costo Prom.: "Bs 318.50" | Lotes/Venc.: Amber pill "2 lotes · Próx: 15/01/2027"
       - "Agua Vital 500ml · SKU: BEB-0004" | Badge "Mercadería" | Stock: "72 UND (3 Cajas x24)" | Costo Prom.: "Bs 2.00" | Lotes/Venc.: Gray "Sin lotes"
       - "Magnesio en Bloque Sala · SKU: SUM-0003" | Purple/Slate badge "Suministro Operativo" | Stock: "4 UND" (Amber Low Stock) | Costo Prom.: "Bs 18.00" | Lotes/Venc.: "Sin lotes"
5. Open Right Slide-Over Drawer (560px wide, #FFFFFF, sticky header & sticky footer) — "Nuevo Artículo de Inventario":
   - Progressive disclosure in 3 clean inset sections (#F3F6FA) so simple users only fill Section 1 while advanced users expand 2 & 3:
     * Section 1 — Identificación y Unidad Base: Category selector ("10.01 · Suplementos"), Nature selector ("Mercadería / Producto Terminado"), Name input ("Creatina Monohidratada 300g"), SKU input ("SUP-0019" with "Auto" badge) + Barcode input with scanner icon ("Escanear EAN/UPC"), Base Unit ("UND — Unidad indivisible") + Min Stock Alert ("5").
     * Section 2 — Presentaciones de Compra (Opcional): Helper "Compra en cajas o packs y controla/vende por unidad individual", compact row showing "Caja Proveedor · Factor: x 12 UND · Barcode caja (opcional)" + link "+ Agregar presentación".
     * Section 3 — Control de Lotes, Caducidad y Venta en POS: Toggle [ON] "Controlar por Lotes", Toggle [ON] "Controlar Fecha de Vencimiento (Descarga FEFO · Alerta 30 días)", and highlighted clean box: Toggle [ON] "Publicar como Vendible Directo en Punto de Venta (POS)" -> POS Category ("Suplementos") + Sale Price ("Bs 210.00").
   - Sticky Footer: Ghost button "Cancelar", primary Orange (#EA580C) button "Guardar Artículo".
```

---

## 🖼️ Prompt 2 — Alta Inicial y Carga Masiva en Cuadrícula Tipo Excel con Plantilla `.xlsx`, Escáner y Borrador Local (`UC-INV-03`)

```text
Design a modern desktop SaaS ERP full-workspace screen (1440x900) in Spanish for Fast Bulk Product Onboarding & Initial Stock Loading ("Alta Inicial y Carga Masiva de Inventario"), built as a super-fast, legible Excel-like Interactive Data Grid with local PC auto-save, barcode scanner burst mode, and official .xlsx template import/validation.

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral 3-level elevation: Canvas #EEF2F7, elevated main grid card #FFFFFF with #D5DEE9 borders, inset toolbar/summary strips #F3F6FA.
- 30% Structural Brand: #5D87FF (active mode pills, selected cell focus ring, secondary action buttons).
- 10% High-Contrast Accent: Vibrant Orange #EA580C (primary button "Confirmar e Importar 24 Artículos").
- Semantic validation colors: Soft Emerald row badge (#ECFDF5 / #059669) for Valid, Soft Amber (#FFFBEB / #D97706) for Auto-SKU Warning, Soft Red cell border & message (#FEF2F2 / #DC2626) for Error to fix before commit.
- Typography: DM Sans, crisp 13px spreadsheet cells, 14px controls, monospace/tabular numbers for SKUs, barcodes, quantities, and "Bs" prices. High visual clarity, zero visual noise.

Layout:
1. Slim Left Navigation Rail (76px) + Topbar with active tab "Carga Masiva".
2. Top Header & Resilience Bar:
   - Left: Title "Alta Inicial y Carga Masiva", subtitle "Registra decenas de artículos con teclado, lector de código de barras o plantilla oficial Excel sin perder tu avance".
   - Center/Right Live Local Persistence Pill (Soft green #ECFDF5 border): Pulsing green dot + "Borrador guardado en esta PC · 25 filas (hace 2 seg)".
   - Action Toolbar Buttons: Outlined blue "Descargar Plantilla Oficial (.xlsx)", Outlined blue "Subir Plantilla (.xlsx / .csv)", subtle helper chip "Soporta Pegar desde Excel (Ctrl+V)".
3. Mode Switcher & Live Validation Summary Bar (#F3F6FA inset strip inside main #FFFFFF card):
   - Left Segmented Switch: "Cuadrícula Detallada (Edición libre)" [ACTIVE in #FFFFFF / #5D87FF] | "Modo Ráfaga con Escáner".
   - Quick Scanner Bar next to it: Barcode icon + input "Escanear código de barras para agregar fila o sumar +1...".
   - Right Validation Counters (filterable pills): Green "23 Listas", Amber "1 Observación (SKU automático)", Red "1 Error por corregir".
4. High-Clarity Spreadsheet Data Grid (#FFFFFF, sticky column headers, comfortable 44px row height, keyboard navigation hints "Tab / Enter"):
   - Columns: `#` | `Estado` | `Código de Barras` | `SKU` | `Nombre del Artículo *` | `Categoría` | `Naturaleza` | `Unidad Base` | `Stock Inicial` | `Costo Unit. (Bs)` | `Lote / Vence (Opc.)` | `Publicar POS` | `Precio POS (Bs)`
   - Show 6 realistic rows demonstrating states clearly:
     * Row 1 (Green check): `777100200301` | `SUP-0001` | `Whey Protein Isolate 2lb` | `10.01 Suplementos` | `Mercadería` | `UND` | `15` | `320.00` | `LOT-09A · 10/2027` | `[x] Sí` | `420.00`
     * Row 2 (Green check): `777100200455` | `BEB-0001` | `Powerade Mora Azul 500ml` | `10.02 Bebidas` | `Mercadería` | `UND` | `48` | `6.50` | `—` | `[x] Sí` | `10.00`
     * Row 3 (Amber info badge "SKU Auto"): `(vacío)` | `Auto -> INS-0001` | `Leche Deslactosada Barra` | `20.01 Insumos` | `Insumo Directo` | `ML` | `12000` | `0.008` | `15/01/2027` | `[ ] No` | `—`
     * Row 4 (Green check): `(vacío)` | `SUM-0001` | `Desinfectante Máquinas 5L` | `30.01 Higiene` | `Suministro Operativo` | `UND` | `6` | `45.00` | `—` | `[ ] No` | `—`
     * Row 5 (Red error badge — highlighted cell on Precio POS): `777998877665` | `SUP-0002` | `Barra Proteica Chocolate` | `10.01 Suplementos` | `Mercadería` | `UND` | `36` | `9.00` | `LOT-11B · 06/2027` | `[x] Sí` | Red bordered empty cell with inline micro-caption `"Falta precio POS"`
     * Row 6 (Active focused row being typed with blue ring).
   - Grid bottom quick bar: "+ Agregar 1 fila", "+ Agregar 10 filas", "Limpiar filas vacías".
5. Sticky Bottom Action Bar (#FFFFFF with top border):
   - Left: Ghost button "Descartar borrador" and keyboard shortcut legend ("Enter: bajar fila · Tab: siguiente celda · Ctrl+V: pegar tabla").
   - Right: Secondary button "Pre-validar todo" and prominent Orange (#EA580C) CTA "Confirmar y Cargar Artículos Validos (24)".
```

---

## 🖼️ Prompt 3 — Recepción de Compras y Carga de Lotes: Modo Rápido vs Modo Compra Formal con `Caja × N` y Caducidad (`UC-INV-04`)

```text
Design a modern desktop SaaS ERP screen (1440x900) in Spanish for Inventory Stock Replenishment, Purchase Receipts & Lot Loading ("Compras, Ingresos y Lotes"), showcasing a dual-speed UX switcher ("Carga Rápida Express" vs "Recepción de Compra / Lotes") and transparent packaging conversion (e.g., buying 3 Boxes x 24 units -> entering 72 Base Units automatically).

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral 3-level elevation: Canvas #EEF2F7, elevated cards #FFFFFF with #D5DEE9 borders, inset sections #F3F6FA with #E2E8F0 borders.
- 30% Structural Brand: #5D87FF (mode switcher active pill, conversion helper badges #ECF2FF, secondary buttons).
- 10% High-Contrast Accent: Vibrant Orange #EA580C (primary CTA "Registrar Ingreso en Almacén").
- Typography: DM Sans, 14px inputs, 13px labels/table headers, crisp tabular numbers for costs and unit math.

Layout:
1. Slim Left Navigation Rail (76px) + Topbar with active tab "Compras y Lotes".
2. Header with Dual-Speed Mode Switcher & Local Draft Pill:
   - Left: Title "Recepción de Mercadería y Carga de Lotes".
   - Center Segmented Control (#F3F6FA pill container):
     * Option 1: "Carga Rápida (Sin factura)" (for simple 15-second stock additions)
     * Option 2 [ACTIVE in #FFFFFF with #5D87FF text & border]: "Recepción de Compra y Lotes"
   - Right: Soft green pill "● Borrador local guardado" + button "Ver Historial de Recepciones".
3. Compact Purchase Document Header Card (#FFFFFF, single clean 4-column row, collapsible):
   - Tipo de Documento ("Factura de Compra"), N.º Documento ("FAC-004821"), Proveedor ("Distribuidora Fitness Bolivia SRL"), Notas opcionales ("Pedido mensual suplementos y bebidas").
4. Fast Barcode / SKU Capture Bar & Lines Card (#FFFFFF):
   - Capture bar (#F3F6FA): Scanner icon + search input "Escanea código de barras (de unidad o de caja cerrada) o busca por SKU / nombre..." + toggle [ON] "Acumular cantidad al escanear repetido" + link "+ Crear artículo nuevo si no existe".
   - Reception Lines Table showing clear packaging conversion and lot/expiration capture:
     * Columns: `Artículo` | `Presentación / Empaque` | `Cant. Ingresada` | `Lote y Vencimiento` | `Costo Ingresado (Bs)` | `Conversión Real a Almacén (Kardex)` | `Subtotal (Bs)`
     * Line 1 (Packaging Conversion Highlight):
       - "Agua Vital 500ml · BEB-0004"
       - Dropdown selected: `"Caja x 24 UND"`
       - Quantity: `3`
       - Lot/Expiry: Gray text `"No aplica"`
       - Entered Cost: `Bs 48.00 / Caja`
       - Highlighted soft-blue conversion chip (#ECF2FF / #325AD8): `"+ 72 UND base · Bs 2.0000 / UND"`
       - Subtotal: `Bs 144.00`
     * Line 2 (Lot + Expiration FEFO Highlight):
       - "Whey Protein Gold 2lb · SUP-0012"
       - Dropdown selected: `"UND (Unidad Base x1)"`
       - Quantity: `10`
       - Lot/Expiry inline pair: Input `"LOT-2026-09"` (with tiny `"Auto"` button) + Date input `"15/08/2027"` (green badge "Vigente · 230d")
       - Entered Cost: `Bs 310.00 / UND`
       - Conversion chip: `"+ 10 UND base · Nuevo WAC estimado: Bs 315.40"`
       - Subtotal: `Bs 3,100.00`
     * Line 3 (Indirect Operational Supply):
       - " Carbón / Magnesio Operativo Sala · SUM-0003" | `"Paquete x 8 UND"` | `2` | `"No aplica"` | `Bs 136.00 / Paq.` | `"+ 16 UND base · Bs 17.00 / UND"` | `Bs 272.00`
5. Sticky Summary Footer Card (#FFFFFF):
   - Breakdown on left/center: "3 líneas · Impacto físico total: +98 Unidades Base · Método de valoración activo: Costo Promedio Ponderado (WAC) + Trazabilidad por Lote".
   - Total on right: Large tabular figure "Total Documento: Bs 3,516.00" + Ghost button "Limpiar" + Prominent Orange (#EA580C) CTA "Registrar Ingreso en Almacén".
```

---

## 🖼️ Prompt 4 — Conteo Físico Ágil con Escáner + Drawer de Altas y Bajas Tipificadas (Consumos Operativos, Mermas y Vencidos) (`UC-INV-06`, `UC-INV-07`)

```text
Design a modern desktop SaaS ERP screen (1440x900) in Spanish showing the Agile Physical Inventory Count workspace ("Conteo y Conciliación Física") in the main view, paired with an open Right Slide-Over Drawer (540px wide) for Typed Operational Stock Write-Offs & Adjustments ("Registrar Baja o Alta Tipificada" — covering Indirect Operational Supplies like charcoal/chalk/cleaning, Expired Lots, and Damage).

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral 3-level elevation: Canvas #EEF2F7, elevated cards/drawer #FFFFFF with #D5DEE9 borders, inset areas #F3F6FA.
- 30% Structural Brand: #5D87FF (active filters, selected reason card border, secondary buttons).
- 10% High-Contrast Accent: Vibrant Orange #EA580C (primary CTA "Confirmar Baja en Kardex").
- Semantic variance indicators: Green (#059669) for Exact Match (0 diff), Crimson (#DC2626 / #FEF2F2) for Shortage (- diff) or Expired Lot, Blue/Teal for Surplus (+ diff).
- Typography: DM Sans, 14px body, 13px table cells, tabular numbers for stock differences and currency impact.

Layout:
1. Background Main Page ("Conteo Físico Ágil por Categoría o Escáner"):
   - Top controls bar (#FFFFFF card): Scope filter ("Categoría: 10.01 · Suplementos Nutricionales"), toggle "Modo Conteo Ciego (ocultar stock esperado)", barcode burst input ("Pistolear código de barras para sumar +1 al conteo..."), and green local save badge "● Progreso guardado en PC (19/22 contados)".
   - Concise Variance Table (#FFFFFF):
     * Columns: `Artículo` | `Stock Sistema` | `Cantidad Contada` | `Diferencia` | `Impacto Valorizado (Bs)`
     * Sample rows showing `28 UND | [ 28 ] | 0 (Cuadrado)`, `15 UND | [ 13 ] | -2 UND | -Bs 620.00 (Faltante)`, `10 UND | [ 11 ] | +1 UND | +Bs 210.00 (Sobrante)`, plus bottom button "Aplicar Conciliación al Kardex".
2. Open Right Slide-Over Drawer (540px wide, #FFFFFF with left shadow, sticky header & footer) — "Registrar Baja o Alta Operativa":
   - Sticky Header: Title "Registrar Baja o Alta Tipificada", subtitle "Descarga suministros operativos, lotes vencidos o mermas con trazabilidad Kardex".
   - Section 1 — Tipo de Movimiento (2x2 clean selectable cards in #F3F6FA, 1 active with #5D87FF border & #ECF2FF tint):
     * Card 1 [ACTIVE]: "Consumo Operativo Interno" — helper "Insumos indirectos: magnesio, carbón, limpieza, agua de sala".
     * Card 2: "Baja por Vencimiento" — helper "Retirar unidades de un lote caducado".
     * Card 3: "Merma / Rotura / Daño" — helper "Envase roto, derrame o pérdida física".
     * Card 4: "Alta por Sobrante / Bonificación" — helper "Muestra sin costo o hallazgo puntual".
   - Section 2 — Artículo, Lote y Cantidad (#F3F6FA inset):
     * Selected item: "Magnesio en Bloque Sala · SUM-0003 (Disponible: 20 UND · WAC: Bs 17.50)" — AND right below show a clean preview note of how Lot selection looks when an item has lots: selector "Lote a descargar: Automático FEFO (o elegir lote vencido específico)".
     * Quantity stepper input: `2 UND` -> automatic valuation preview box: "Impacto contable de salida: 2 UND x Bs 17.50 = Bs 35.00 (Gasto Consumo Operativo)".
   - Section 3 — Motivo / Observación Auditable:
     * Text input filled: "Entrega de 2 bloques a zona de pesas y calistenia para la semana".
   - Sticky Footer: Ghost button "Cancelar", Prominent Orange (#EA580C) CTA "Confirmar Movimiento en Kardex".
```

---

## 🖼️ Prompt 5 — Catálogo Comercial (`/catalog` sin pestaña legacy Materias Primas) + Drawer de Vendible Paso 2 Renovado (`UC-INV-02`, `UC-INV-05`)

```text
Design a modern desktop SaaS ERP screen (1440x900) in Spanish for the Commercial POS Catalog ("Catálogo Comercial"), explicitly removing any legacy "Materias Primas" tab from the top navigation (showing only the 6 clean commercial tabs) and showcasing the open Right Slide-Over Drawer (580px wide) on Step 2 ("Inventario y Composición BOM") connected seamlessly to the Single Inventory Master.

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral 3-level elevation: Canvas #EEF2F7, elevated cards/drawer #FFFFFF with #D5DEE9 borders, inset step sections #F3F6FA with #E2E8F0 borders.
- 30% Structural Brand: #5D87FF (active commercial tab, active accordion step header, segmented option pills).
- 10% High-Contrast Accent: Vibrant Orange #EA580C (primary CTA "Guardar Producto").
- Typography: DM Sans, 14px inputs/body, 13px labels, clean tabular numbers for prices, recipe quantities, and base costs.

Layout:
1. Background Page ("Catálogo Comercial"):
   - Top Sub-Navigation Tabs showing ONLY the 6 clean commercial tabs: "Productos / Servicios" [ACTIVE], "Listas de Venta", "Categorías POS", "Combos", "Complementos", "Reglas de Precios" (NO "Materias Primas" tab anywhere).
   - Clean table of sellables in the background showing badges for strategy: "Venta Directa 1:1 (Stock: 72)", "Receta BOM (Costo: Bs 11.40)", "Servicio (Sin stock)".
2. Open Right Slide-Over Drawer (580px wide, #FFFFFF, sticky header "Configurar Producto Vendible" & sticky footer):
   - Uses 3 collapsible Accordion Step Cards (`Step 1` collapsed with green check summary `"1. Datos Comerciales · Batido Proteico Frutos Rojos · Bs 28.00"`, `Step 2` EXPANDED, `Step 3` collapsed `"3. Complementos y Fotografía"`).
   - Inside EXPANDED Step 2 ("2. Inventario y Composición"):
     * Top Dropdown "Tipado del Producto / Servicio": showing 3 clear archetypes:
       1) "Producto Físico Directo (Reventa 1:1 o Pack)"
       2) "Producto Elaborado (Receta por Insumos de Inventario)" [SELECTED]
       3) "Servicio / Membresía / Intangible (Sin inventario)"
     * Show clearly inside Step 2 the clean BOM Recipe Builder connected directly to the Single Inventory Master:
       - Toggle [ON] "Descontar automáticamente insumos de Inventario al vender en POS".
       - Searchable row to add components directly from Inventory Master: Dropdown `"Buscar insumo o empaque en Inventario (ej. Leche, Whey granel, Vaso)..."` + Quantity input `"250"` + unit badge `"ML"` + button `"+ Agregar"` + subtle inline link `"+ Crear insumo rápido en Inventario"` (with a compact inline micro-card preview showing Name, Base Unit, Cost so users never need to leave the drawer).
       - Clean Component Lines List (#FFFFFF bordered box):
         * `Whey Vainilla a Granel (INS-0004)` | `35 GR` | `Costo: Bs 6.30` | `×`
         * `Leche Deslactosada (INS-0001)` | `250 ML` | `Costo: Bs 2.10` | `×`
         * `Mix Frutos Rojos Congelados (INS-0008)` | `80 GR` | `Costo: Bs 2.20` | `×`
         * `Vaso + Tapa Domo 16oz (EMP-0002)` | `1 UND` | `Costo: Bs 0.80` | `×`
       - Live Recipe Cost & Margin Summary Strip (#ECF2FF soft blue inset): `"Costo Base Total (WAC): Bs 11.40 · Precio Venta: Bs 28.00 · Margen Bruto Estimado: Bs 16.60 (59.3%)"`.
     * Also include a subtle visual callout box at the bottom of Step 2 illustrating the compact toggle when "Producto Físico Directo" is chosen instead: segmented pill `"Crear ficha nueva en Inventario (1-clic)"` vs `"Vincular a artículo existente de Inventario (Factor por venta: 1 UND o Pack x6)"`.
   - Sticky Footer: Ghost button "Cancelar", Orange (#EA580C) primary button "Guardar Producto".
```

---

## 🖼️ Prompt 6 — Centro de Reportería Consolidada de Inventario en `/reports` (`UC-INV-09`)

```text
Design a modern desktop SaaS ERP screen-first interactive Analytics & Reporting view (1440x900) in Spanish inside the Reports Center ("Centro de Reportes — Inventario y Almacén"), highlighting Lot Cost vs Weighted Average Cost (WAC), Expiration Traffic-Light Semaphores, and Category Tree filtering with on-demand print/export.

Design System & 60-30-10 Color Palette (Tecton Light):
- 60% Neutral 3-level elevation: Canvas #EEF2F7, elevated report cards/charts/tables #FFFFFF with #D5DEE9 borders, inset filter bar #F3F6FA.
- 30% Structural Brand: #5D87FF (active report selector card, chart bars, secondary actions).
- 10% High-Contrast Accent: Vibrant Orange #EA580C ("Actualizar Consulta" / primary action).
- Traffic-light lot expiry badges: Crimson Red (#DC2626 / #FEF2F2) for "VENCIDO (Bloqueado en POS)", Amber (#D97706 / #FFFBEB) for "Por vencer <= 30 días", Emerald (#059669 / #ECFDF5) for "Vigente".
- Typography: DM Sans, 14px controls, 13px dense clean report table, tabular numbers for exact comparison between Lot Unit Cost and Product Weighted Average Cost (WAC).

Layout:
1. Slim Left Navigation Rail (76px, "Reportes" active) + Topbar.
2. Top Module Group & 3 Inventory Report Selector Cards (1 row of 3 selectable cards):
   - Card 1: "Stock Actual y Valorización Ponderada" — description "Existencias y valor contable WAC por árbol de categorías y sucursal".
   - Card 2 [ACTIVE with #5D87FF border & #ECF2FF badge]: "Lotes, Costos por Lote y Vencimientos" — description "Comparativa de costo real de cada lote vs costo promedio y semáforo FEFO de caducidad".
   - Card 3: "Compras, Consumos Operativos y Mermas" — description "Flujo valorizado de entradas, ventas POS, insumos indirectos y bajas por período".
3. Interactive Filter Bar Card (#FFFFFF):
   - Sucursal ("Sede Central" + option "Consolidado Empresa"), Categoría del Árbol ("Todas" / "10.01 · Suplementos"), Estado de Vencimiento ("Todos", "Vencidos", "Próximos 30 días", "Próximos 60 días"), Buscador SKU/Lote, and right-aligned buttons: Outlined "Exportar Excel / CSV", Outlined "Imprimir Reporte", Orange (#EA580C) "Aplicar Filtros".
4. KPI Row + Clean Interactive Horizontal Summary Chart:
   - 4 KPI Cards: "Valor Total en Lotes Activos: Bs 29,450.00", "Lotes Vencidos (Bloqueados): 1 lote · Bs 620.00" (red highlight), "Por Vencer en <= 30 días: 3 lotes · Bs 3,840.00" (amber highlight), "Lotes Vigentes (> 30d): 24 lotes · Bs 24,990.00" (green highlight).
   - Compact clean SVG bar chart card showing Value (Bs) grouped by Expiry Window ("Vencidos", "1–30 días", "31–60 días", "61–90 días", "+90 días / Sin vencimiento").
5. Detailed Lot Valuation & Expiry Table Card (#FFFFFF):
   - Columns: `Artículo / Categoría` | `Código de Lote` | `Ingreso` | `Vencimiento (Semáforo)` | `Remanente` | `Costo Unit. Lote (Bs)` | `Costo Prom. Producto WAC (Bs)` | `Valor Lote (Bs)`
   - Sample rows clearly contrasting individual lot cost vs product weighted average cost:
     * `Creatina Creapure 300g (10.01)` | `LOT-2026-01` | `10/03/2026` | Red pill `"VENCIDO · 15/12/2026 (Bloqueado)"` | `3 UND` | `Bs 195.00` | `Bs 204.50` | `Bs 585.00`
     * `Whey Protein Gold 2lb (10.01)` | `LOT-2026-05` | `12/06/2026` | Amber pill `"Vence en 18 días · 15/01/2027"` | `8 UND` | `Bs 300.00` | `Bs 318.50` | `Bs 2,400.00`
     * `Whey Protein Gold 2lb (10.01)` | `LOT-2026-09` | `20/11/2026` | Green pill `"Vigente · 15/08/2027"` | `20 UND` | `Bs 325.90` | `Bs 318.50` | `Bs 6,518.00`
     * `Barras Proteicas Caja (10.01)` | `AUTO-20261210` | `10/12/2026` | Amber pill `"Vence en 25 días · 22/01/2027"` | `36 UND` | `Bs 9.00` | `Bs 9.20` | `Bs 324.00`
```
