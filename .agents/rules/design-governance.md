# Reglas de Gobernanza de Diseño (Design System v3 y Google Stitch)

Normas obligatorias para prototipar y construir interfaz del ERP (`frontend/`). La especificación visual completa está en [05_design_system.md](../../docs/sdd/05_design_system.md); aquí solo se fijan las decisiones que no se negocian por pantalla.

---

## 1. Design System v3 en todas partes
- **OBLIGATORIO:** Toda pantalla, componente y prototipo nuevo o modificado usa Design System v3 (sus tokens, temas y componentes).
- **Mejora continua:** si falta un elemento gráfico común, se agrega al UI Kit (`frontend/src/app/shared/components/ui/`) y a `05_design_system.md`, y se reutiliza desde ahí.
- **PROHIBIDO:** Resolverlo con una variante local de la pantalla.

---

## 2. Proyecto de Stitch por defecto
- **OBLIGATORIO:** Todo prototipo se genera en **`PowerFit Gym POS & Attendance`** (`16813916984018249661`), salvo que el usuario indique explícitamente otro proyecto.
- **Alternativa autorizada (31/12/2026):** **`TectonERP`** (`1983076949992787988`), porque Stitch rechaza generar en PowerFit desde agentes. Usa el mismo Design System v3 (`Tecton Claro — Design System v3`), que se indica en cada generación.
- **Corregir en sitio:** reunir todas las observaciones y cambiar solo lo observado en las pantallas existentes. Para ajustes pequeños, descargar el HTML, corregirlo y subirlo con `update_screen` al mismo id. Usar `edit_screens` solo para cambios de estructura, porque crea otra pantalla, y generar desde cero solo las que no existen.
- **PROHIBIDO:** Acumular copias corregidas junto a las originales.
- **PROHIBIDO:** Crear otro proyecto por iniciativa propia. Si Stitch rechaza la generación, detenerse e informar al usuario del error exacto.

---

## 3. Navegación interna: chips flotantes en el Topbar
- **OBLIGATORIO:** Las secciones de un módulo se muestran como chips flotantes al centro del Topbar (`<app-module-context-chips>`, `05_design_system.md` §7).
- **Subniveles:** al abrir un registro o un flujo (un turno, un cierre), las opciones hermanas se contraen y el mismo menú muestra `← Volver a …` y lo abierto, con `activeExtension`.
- **PROHIBIDO:** Pestañas subrayadas o barras de pestañas dentro del contenido, botones propios de volver, o repetir como título lo que ya indica la opción activa.
- **Permitido:** chips que filtran una lista dentro del detalle de un registro (por ejemplo, *Ventas · Gastos · Devoluciones* en la revisión de un turno). No navegan el módulo: cambian qué lista se ve.

---

## 4. Drawer relativo por defecto
- **Relativo (`<app-drawer pageDrawer>`), por defecto:** formularios, detalles y flujos guiados. Empuja el contenido del módulo, sin fondo oscuro y con el Topbar accesible.
- **Absoluto (altura completa, a nivel de `AppComponent`), caso especial:** acompaña a toda la aplicación y no pertenece a un módulo. Hoy solo el tour guiado y los accesos en vivo.
- **OBLIGATORIO:** Justificar por escrito y validar con el usuario cualquier nuevo drawer absoluto.
- **Modal:** solo para decisiones críticas (`05_design_system.md` §8).

---

## 5. Tablas: paginación y móvil
- **OBLIGATORIO:** Toda tabla que pueda crecer usa `<app-table-pagination>`.
- **OBLIGATORIO:** Por debajo de `md` (768px) cada registro es una fila apilada con `appStackedRows` (`05_design_system.md` §9), sin desplazamiento horizontal.
- **Adopción gradual:** se aplica a las tablas nuevas y a las de cada función en la que se trabaje. Las demás se migran cuando toque su módulo.

---

## 6. Revisión antes de presentar un prototipo

Los generadores no conocen estas reglas: hay que **escribirlas en la instrucción** y **comprobar la imagen resultante**. Si un punto falla, se corrige antes de enviarlo al usuario.

- [ ] Está en el proyecto de Stitch por defecto o en su alternativa autorizada.
- [ ] Usa el shell, los colores y la tipografía de Design System v3.
- [ ] La navegación interna son chips en el Topbar, con los nombres vigentes en la aplicación. En un subnivel se contraen y muestran `← Volver a …`.
- [ ] Ningún título repite la opción activa.
- [ ] Las tablas que crecen tienen paginación y su versión móvil en filas.
- [ ] El drawer es relativo: el contenido sigue visible y sin fondo oscuro.
- [ ] Textos en español, moneda `Bs.` y fechas `dd/MM/yyyy`.
- [ ] No muestra menús, botones ni datos que no existan o no se hayan acordado.
