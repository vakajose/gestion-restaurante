---
title: "Estándar de Wiki In-App y Documentación para Usuario Final"
category: "sdd"
task: "TASK-1103"
pb: "PB-117"
status: "approved"
tags:
  - wiki
  - ux
  - onboarding
  - documentation
  - stitch
  - pb-117
last_updated: "2026-12-29"
---

# 06 — Estándar Oficial de Wiki In-App y Manuales de Usuario Final (`TASK-1103` / `PB-117`)

> **Decisión clave de producto:** La **documentación técnica** (SDD, ADRs, arquitectura, diagramas Mermaid) y la **Wiki de Usuario Final** (`/help/wiki`) son **superficies estrictamente separadas**. Ambas deben mantenerse coherentes en reglas de negocio, pero la Wiki utiliza lenguaje **100% cotidiano** (prohibido citar rutas de código, tablas, migraciones, enums, APIs, DTOs, ADRs o términos como `Dexie` / `Kardex` técnico). Usar siempre terminología oficial de negocio (ej. **"Lista de Ventas"**, **"Sin conexión"**, **"Turno de Caja"**, **"Control de Caja"**, **"Socio"**, **"Pase QR"**).

---

## 1. Arquitectura de Profundidad Progresiva (Solo Interna)

La documentación se estructura en 4 capas internas para escalar desde el primer ingreso hasta el detalle exhaustivo de cada parámetro. **Regla inviolable de UX:** Nunca mostrar las etiquetas `"Nivel 0"`, `"Nivel 1"`, `"Nivel 2"` ni `"Nivel 3"` al usuario final.

| Capa interna | Nombre visible para el usuario | Referente adoptado | Organización | Artefactos visuales principales |
| :--- | :--- | :--- | :--- | :--- |
| **Nivel 0** | **Checklist de Primer Día** *(badge `"Primer ingreso"`)* | Onboarding minimalista | Panel lateral derecho (`340px`), 5 metas sin spotlight invasivo | Barra de progreso, enlace directo + instalar app. Desaparece al completarse (retira botón de esquina) y se reactiva desde la portada de la Wiki. |
| **Nivel 1** | **Empieza aquí** *(badge `"Básico"`)* | Diátaxis Tutorial + Square POS | **Flujos transversales completos** (sin hablar de módulos internos) | Pirámide invertida (2 líneas), CTA directo a pantalla, stepper visual `1..N`, **capturas anotadas `.webp`** con globos numerados, **micro-clips `.mp4`/`.webm`** puntuales (< 400 KB) y enlace al siguiente flujo. |
| **Nivel 2** | **Operación por Área** *(badge `"Operación"`)* | Diátaxis How-To + Notion + Linear | **Agrupado por Área de trabajo** con pantalla intermedia de listado del área | **Diagramas SVG editoriales** con énfasis de color por estado/decisión, **3 callouts semánticos diferenciados por color**, pasos concisos y acordeón **`"¿Algo salió mal?"`**. |
| **Nivel 3** *(Fase posterior)* | **Parámetros y Configuración** *(badge `"Referencia"`)* | Diátaxis Reference + Tablas Stripe/Notion | **100% por pantalla de configuración** | Cero muros de prosa: buscador/filtros locales, tabla escaneable (`Parámetro` · `Qué hace` · `Opciones` · `Impacto`) + panel lateral de vista rápida (*Activado vs Desactivado* + *Ejemplo práctico*). |

---

## 2. Reglas de Navegación, Layout y Diseño Visual (Stitch v3.1)

Referencia visual aprobada en el proyecto maestro **`PowerFit Gym POS & Attendance`** ([Abrir en Stitch Canvas](https://stitch.google.com/projects/16813916984018249661)):

| Pantalla | Node ID Stitch | Propósito |
| :--- | :--- | :--- |
| **Wiki — Portada (Centro de Ayuda)** | `node_7850285711350909548` | Buscador protagonista + `Empieza aquí` + `Operación por Área` + accesos discretos a `Parámetros` y reactivación de `Checklist de Primer Día`. |
| **Wiki — Checklist de Primer Día** | `node_7850285711350907316` | Panel lateral minimalista sobre el Lanzador de Apps (sin spotlight oscuro). |
| **Wiki — Guía Básica: Tu primer turno** | `node_2735282698897879583` | Lector transversal con captura anotada, micro-clip y navegación de subnivel. |
| **Wiki — Área de Operación: Punto de Venta y Caja** | `node_17496342653037147338` | Lista intermedia de guías del área + buscador local + navegación lateral `Otras áreas`. |
| **Wiki — Guía de Operación: Anular ticket cobrado** | `node_3545023465870028137` | Lector How-To con diagrama SVG a color, 3 callouts semánticos y acordeón `¿Algo salió mal?`. |
| **Wiki — Referencia: Parámetros de Gimnasio** | `node_3869511131633143550` | Tabla filtrable + panel de vista rápida *Activado vs Desactivado*. |

### Reglas de UX obligatorias para implementación (`TASK-1104`, `TASK-1111`–`TASK-1113`)
1. **Sin filtros de nivel ni selector de rubro en la portada:** El sistema ya conoce el rubro del negocio (`RESTAURANT` / `GYM`) y solo muestra las guías y áreas aplicables.
2. **Navegación de subnivel en el Topbar:** Reutilizar `app-module-context-chips` (mismo patrón flotante de Inventario) para volver atrás y mostrar el título corto de la guía o área activa:
   - `[ ← Volver a Centro de Ayuda | Tu primer turno · 3 min ]`
   - `[ ← Volver a Centro de Ayuda | Punto de Venta y Caja · 5 guías ]`
   - `[ ← Volver a Punto de Venta y Caja | Anular ticket · 4 min ]`
3. **Scroll relativo al componente (NO al viewport):** En vistas extensas (listados de área, lectores largos, tabla de parámetros y paneles laterales de vista rápida), el desplazamiento debe quedar encapsulado en su contenedor (`overflow-y-auto` con altura acotada al shell), evitando scroll global incómodo de toda la ventana.
4. **Iconografía en tarjetas:** Cada tarjeta de flujo y área lleva un icono `<app-icon>` coherente, tiempo estimado y rol sugerido.
5. **Callouts semánticos en 3 colores diferenciados:** Usar tarjetas con código de color claro según el caso:
   - **Atención / Precaución (ámbar):** restricciones, trazabilidad, acciones irreversibles.
   - **Sin conexión (verde/menta):** comportamiento offline y sincronización automática.
   - **Consejo (azul/celeste):** atajos, buenas prácticas operativas.
6. **Diagramas SVG editoriales con énfasis de color:** Destacar decisiones, bifurcaciones, éxitos y alertas con colores armónicos al Design System (siguiendo los diseños aprobados en Stitch y `/diagram-design`).
7. **Seguridad de renderizado:** Mantener parser AST tipado **sin `[innerHTML]`** (cero riesgo XSS).

---

## 3. Estándar Multimedia y Optimización

- **Capturas anotadas (`.webp`):** Generadas mediante script Playwright reproducible sobre datos limpios, anotadas con globos numerados (`1`, `2`, `3`) señalando los botones reales, y ampliables con lightbox al clic.
- **Diagramas de flujo (`.svg`):** Reservados para procesos multi-estado o decisiones (ej. anulación con PIN y destino de stock, ciclo de suscripción, check-in recepción/kiosco).
- **Micro-clips cortos en loop (`.mp4` / `.webm`, `< 400 KB`, silenciosos):** Solo en flujos estrella con mucho movimiento (ej. *Cobro POS*, *Cierre/Arqueo de Caja*, *Alta de socio + venta de plan*, *Check-in QR*). Prohibidos GIFs pesados.
- **Búsqueda offline inteligente:** Instantánea, tolerante a tildes y con diccionario de sinónimos (ej. *"devolver plata"* → *"Anular ticket"*).

---

## 4. Mapa Exhaustivo de Contenidos (ERP Tecton)

### Checklist de Primer Día *(interno: Nivel 0 — `TASK-1111`)*
1. Tu enlace directo e instalar la app.
2. Crear tu primer producto, plan o servicio.
3. Abrir tu primera caja y hacer una venta de prueba.
4. *(Gimnasio)* Registrar tu primer socio y probar su Pase QR.
5. Explorar el Centro de Ayuda *(cierra el checklist y oculta el botón de la esquina)*.

### `Empieza aquí` — Flujos Transversales *(interno: Nivel 1 — `TASK-1112`)*
1. Ingresar al sistema, cambiar de sucursal y tu perfil *(Todos · 2 min)*.
2. Tu primer turno: abrir caja, vender y cobrar *(Todos · 3 min · Micro-clip #1)*.
3. Cerrar tu turno y cuadrar la caja sin errores *(Todos · 2 min · Micro-clip #2)*.
4. Cargar tus primeros productos, precios y fotos *(Todos · 3 min)*.
5. Preparar tu **Lista de Ventas** y abrir la jornada *(Todos / Gastronomía · 2 min)*.
6. Dar de alta un socio, venderle un plan y entregarle su Pase QR *(Gimnasio · 4 min · Micro-clip #3)*.
7. Controlar ingresos en Recepción y Kiosco *(Gimnasio · 3 min · Micro-clip #4)*.

### `Operación por Área` *(interno: Nivel 2 — `TASK-1112`)*
- **Punto de Venta y Caja:** Anulaciones y PIN de supervisor · Movimientos de caja menor y reimpresión · Operación sin internet · Supervisión de turnos abiertos.
- **Catálogo y Listas de Ventas:** Combos, variantes y reglas de precios · Listas de Ventas por Inclusión vs Exclusión y días predeterminados.
- **Inventario y Almacén:** Artículos, carga masiva inicial, entradas/compras, ajustes y mermas · Productos elaborados (recetas), costo automático, margen y lectura de movimientos.
- **Gimnasio, Socios y Kiosco** *(rubro Gimnasio)*: Planes por duración vs sesiones, pases de prueba y renovaciones · Congelamientos (freeze), cambios de plan y alertas · Configuración y operación de Kiosco autónomo.
- **Personal, Reportes y Finanzas:** Jornadas comerciales, gastos y aprobaciones · Personal, horarios/turnos y compensaciones · Centro de Reportes *(incluyendo reporte interactivo de Inventario)* y exportaciones.
- **Empresa, Seguridad e Impresoras:** Sucursales, usuarios, roles/permisos y papelera · Impresoras térmicas (58/80 mm, navegador, USB/Bluetooth, red local) y plantillas de comprobantes.

### `Parámetros y Configuración` *(interno: Nivel 3 — `TASK-1113`, posterior)*
Cobertura 100% tabular de cada parámetro del sistema: Gimnasio y Control de Acceso · Caja, POS y Anulaciones/PIN · Impresión Térmica y Red Local · Matriz de Permisos por Rol · Empresa, Sucursales y Zona Horaria.

---

## 5. Visión Futura: Asistente IA Contextual (`TASK-1114`)

- **No bloquea la capacitación actual:** Primero entregamos búsqueda offline con sinónimos (\$0, instantánea).
- **Sin RAG vectorial inicial:** El conocimiento completo filtrado por rubro y permisos rondará ~5k–15k tokens por consulta, manejable directamente con ventana de contexto larga y cacheable (ej. Gemini Flash-Lite ~\$0.25–\$0.30/1M entrada o equivalente).
- **Agnóstico al proveedor:** Configuración en Backoffice para cambiar proveedor/modelo en cualquier momento, con límites de uso, base para monetización por créditos y posible modalidad BYOK (*Bring Your Own Key*) por empresa.
