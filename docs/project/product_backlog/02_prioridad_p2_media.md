---
title: "Product Backlog Vivo: Prioridad P2 (Media Prioridad)"
category: "product-backlog"
priority: "P2"
tags:
  - backlog
  - p2
  - medium-priority
  - architecture
  - hardware
  - ux
last_updated: "2026-11-25"
status: "active"
---

# 🟡 Product Backlog Vivo — Prioridad P2 (Media Prioridad)

> [!NOTE]
> **Definición de Prioridad P2:** Mejoras arquitectónicas no bloqueantes, integraciones de hardware, estándares fiscales, presencia web/marketing y optimizaciones de UX.  
> **Histórico Archivado:** Los ítems P2 completados o reemplazados en Sprints 3–5 (`PB-036`, `PB-040`, `PB-045`, `PB-048`, `PB-059`) residen cerrados en [`docs/project/sprints/README.md`](../sprints/README.md); `PB-061` fue elevado a `P1`.  
> ⬅️ **Navegación:** [Índice General del Backlog](./README.md) | [Prioridad P0](./00_prioridad_p0_critica.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Ítems P2 Pendientes

| Identificador | Título | Categoría | Estado / Sprint | Tareas Asociadas |
| :--- | :--- | :--- | :--- | :--- |
| **PB-081** | Auditoría y Limpieza del Botón Contextual *"Opciones del turno"* (3 puntos) sin Acciones en POS | POS / UI/UX | Sprint 7 (Ola 1) | `TASK-702` |
| **PB-069** | Corrección de Contraste en Modo Oscuro en Backoffice (Observabilidad, Badges, Loggers y Navegación) | Backoffice / UI/UX | Sprint 7 (Ola 1) | `TASK-703` |
| **PB-050** | Configuración Dinámica y Duplicación de Plantillas de Menú en Apertura de Turno | Catálogo & Turnos POS / UX | Sprint 7 (Ola 2) | `TASK-710` *(con `PB-079`)* |
| **PB-080** | Separación de Resumen Ejecutivo (Modal) y Detalle Completo Navegable de Ventas del Día en Finanzas | Finanzas / UI/UX | Sprint 7 (Ola 5) | `TASK-717` |
| **PB-076** | Generalización del Flujo de Cancelación, Devolución y Descarte Multi-Rubro con Integración Inventario | POS & Inventario / Multi-Rubro | Sprint 8 | `TASK-802` |
| **PB-008** | Módulo de Impresión Directa Multiplataforma y Hardware Térmico (ESC/POS, Red/WiFi, Bluetooth) | Hardware / POS | Sprint 8 | `TASK-803` |
| **PB-006** | Desacoplamiento y Compatibilidad Multi-Motor SQL | Arquitectura de Datos | En Backlog | Por Planificar |
| **PB-007** | Facturación Electrónica Oficial | Integraciones Fiscales | En Backlog | Por Planificar |
| **PB-013** | Evolución a Modelo de Dominio Rico en Entidades Transaccionales | Arquitectura de Dominio / DDD | En Backlog | Por Planificar |
| **PB-014** | Polimorfismo e Inyección Dinámica del Strategy Pattern en Kardex | Patrones de Diseño | En Backlog | Por Planificar |
| **PB-015** | Extracción de Generador de Secuencia Diaria de Comandas | Clean Code & Concurrencia | En Backlog | Por Planificar |
| **PB-064** | Separación de Dominios (`app.` vs raíz) y Aislamiento de Reputación Email | Infraestructura & Entregabilidad | En Backlog | Por Planificar |
| **PB-065** | SEO Técnico (`sitemap.xml`, `robots.txt`, Search Console) e Imagen Open Graph (`1200×630`) | Web Pública & Presencia Digital | En Backlog | Por Planificar |
| **PB-066** | Analítica de Producto para Embudo de Onboarding y Detección de Fricción | Analítica & UX / Producto | En Backlog | Por Planificar |
| **PB-067** | Gobernanza de Cookies, Banner Simétrico (Aceptar/Rechazar) y Carga Diferida de Analítica | Privacidad & Compliance (RGPD/AEPD) | En Backlog | Por Planificar |
| **PB-084** | Jerarquía Tonal y Contraste Visual en Modo Oscuro/Claro (Combos, Formularios y Superficies) | UI/UX & Temas | Candidato Sprint 9 *(relacionado `PB-052`)* | Por Planificar |
| **PB-090** | Idempotencia Transversal (`Idempotency-Key`) en Caja, Inventario y Pagos de Suscripción | Core, Finanzas & Resiliencia | En Backlog (Candidato Sprint 10) | Por Planificar |

---

## Detalle Exhaustivo de Requerimientos P2 Pendientes

<a id="pb-006"></a>
### PB-006 [CORE] [ARQUITECTURA]: Desacoplamiento y Compatibilidad Multi-Motor SQL
- **Categoría:** Arquitectura de Datos | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Abstracción de dialectos relacionales en consultas JPA manteniendo estándar ANSI SQL para garantizar portabilidad futura.

---

<a id="pb-007"></a>
### PB-007 [POS] [NEGOCIO]: Facturación Electrónica Oficial
- **Categoría:** Integraciones Fiscales | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Emisión de facturas electrónicas oficiales con firma digital, QR tributario y contingencia offline ante servicios de impuestos nacionales.

---

<a id="pb-008"></a>
### PB-008 [POS] [INFRA]: Módulo de Impresión Directa Multiplataforma y Hardware Térmico (ESC/POS, Red/WiFi, Bluetooth)
- **Categoría:** Hardware / POS & Conectividad Multiplataforma | **Prioridad:** `P2 - Media` | **Estado:** `Completado en Sprint 8 (TASK-803; base PB-075)`
- **Alcance:** Compatibilidad con impresoras térmicas de rollo de distintos anchos (`58mm`, `80mm`) vía Red TCP/IP / WiFi, Bluetooth y USB/local según plataforma, con invocación directa consumiendo las plantillas de texto de [`PB-075`](./01_prioridad_p1_alta.md#pb-075).

---

<a id="pb-013"></a>
### PB-013 [CORE] [ARQUITECTURA]: Evolución a Modelo de Dominio Rico (`Rich Domain Model`) en Entidades Transaccionales
- **Categoría:** Arquitectura de Dominio / DDD | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Encapsulamiento de lógica transaccional dentro de `Order` y `CashShift`, evitando modelos anémicos y dispersión de reglas en servicios.

---

<a id="pb-014"></a>
### PB-014 [INVENTORY] [ARQUITECTURA]: Polimorfismo e Inyección Dinámica del Strategy Pattern en Kardex
- **Categoría:** Patrones de Diseño / Módulo Inventory | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Inyección dinámica de estrategias mediante `Map<InventoryDeductionMode, DeductionStrategy>`, garantizando cumplimiento del Principio Abierto/Cerrado (OCP).

---

<a id="pb-015"></a>
### PB-015 [POS] [ARQUITECTURA]: Extracción de Generador de Secuencia Diaria de Comandas (`SRP` en POS)
- **Categoría:** Clean Code & Concurrencia / Módulo POS | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Delegación de correlativos diarios (`T-1001`) a un servicio atómico especializado seguro ante alta concurrencia.

---

<a id="pb-050"></a>
### PB-050 [CATALOG/POS] [UI/UX]: Configuración Dinámica, Edición y Duplicación de Plantillas de Menú en Apertura de Turno
- **Categoría:** Catálogo & Operación POS | **Prioridad:** `P2 - Media` | **Estado:** `Planificado en Sprint 7 — Ola 2 (TASK-710, consolidado con PB-079)`
- **Alcance:** Permitir ajustar platos, activar/desactivar ítems y guardar variantes como nueva plantilla de menú directamente desde el flujo de apertura sin salir del flujo operativo.

---

<a id="pb-064"></a>
### PB-064 [INFRA/DOMINIOS] [ARQUITECTURA]: Separación de Dominios (`app.` vs raíz) y Aislamiento de Reputación Email
- **Categoría:** Infraestructura & Entregabilidad SaaS | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Publicar landing comercial en dominio raíz y app operativa en subdominio `app.`, con subdominios SPF/DKIM/DMARC separados para correo transaccional vs marketing.

---

<a id="pb-065"></a>
### PB-065 [WEB/SEO] [MARKETING]: SEO Técnico (`sitemap.xml`, `robots.txt`, Search Console) e Imagen Open Graph (`1200×630`)
- **Categoría:** Web Pública & Presencia Digital | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** `sitemap.xml`, `robots.txt`, registro en Google Search Console e imagen `og:image` `1200×630` px con metaetiquetas sociales.

---

<a id="pb-066"></a>
### PB-066 [ANALYTICS/UX] [BI]: Analítica de Producto para Embudo de Onboarding y Detección de Fricción
- **Categoría:** Analítica & UX / Producto | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Instrumentar eventos clave del embudo desde el registro hasta la primera venta POS evaluando opciones *privacy-first / cookieless*.

---

<a id="pb-067"></a>
### PB-067 [PRIVACY/COMPLIANCE] [SEGURIDAD/UX]: Gobernanza de Cookies, Banner Simétrico (Aceptar/Rechazar) y Carga Diferida de Analítica
- **Categoría:** Privacidad & Compliance (RGPD / AEPD) | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Carga estrictamente diferida tras consentimiento explícito con botones simétricos Aceptar/Rechazar (o exención documentada si se usa analítica 100% *cookieless*).

---

<a id="pb-069"></a>
### PB-069 [BACKOFFICE] [UI/UX]: Corrección de Contraste en Modo Oscuro en Backoffice (Observabilidad, Badges, Loggers y Navegación)
- **Categoría:** Backoffice SaaS / UI/UX & Accesibilidad | **Prioridad:** `P2 - Media` | **Estado:** `Planificado en Sprint 7 — Ola 1 (TASK-703; Origen: OBS-024)`
- **Alcance:** Ajustar tokens/clases `dark:` en `ObservabilityPage`, `Badge`/`StatusBadge` y botones de navegación cumpliendo WCAG AA.

---

<a id="pb-076"></a>
### PB-076 [POS/INVENTORY] [ARQ/NEGOCIO]: Generalización del Flujo de Cancelación, Devolución y Descarte Multi-Rubro con Integración Opcional a Inventario
- **Categoría:** POS, Devoluciones & Inventario / Multi-Rubro | **Prioridad:** `P2 - Media` | **Estado:** `Completado en Sprint 8 (TASK-802; Origen: Punto 6)`
- **Alcance:** Abstraer la consulta de cancelación/devolución de restaurante (*¿elaborado en cocina?*) hacia estrategias por rubro (merma/descarte vs reingreso a stock) conectadas opcionalmente a `modules.inventory` (`PB-071`).

---

<a id="pb-080"></a>
### PB-080 [FINANCE] [UI/UX]: Separación de Resumen Ejecutivo (Modal) y Detalle Completo Navegable de Ventas del Día en Finanzas
- **Categoría:** Finanzas & Auditoría / UI/UX | **Prioridad:** `P2 - Media` | **Estado:** `Planificado en Sprint 7 — Ola 5 (TASK-717; Origen: Punto 12)`
- **Alcance:** Extraer componente analítico reutilizable para que *"Resumen"* muestre una síntesis ejecutiva real en modal y *"Ver detalle"* abra la vista completa navegable en `/finance` con botón de retorno.

---

<a id="pb-081"></a>
### PB-081 [POS] [UI/UX]: Auditoría y Limpieza del Botón Contextual *"Opciones del turno"* (3 puntos) sin Acciones en POS
- **Categoría:** POS / Higiene de Interfaz | **Prioridad:** `P2 - Media` | **Estado:** `Planificado en Sprint 7 — Ola 1 (TASK-702; Origen: OBS-028)`
- **Alcance:** Auditar el propósito del botón de 3 puntos sin opciones en POS y retirarlo (o cablearlo si existiese una acción real pendiente).

---

<a id="pb-084"></a>
### PB-084 [UI/UX] [THEME]: Jerarquía Tonal y Contraste Visual en Modo Oscuro/Claro (Creador de Combos y Superficies)
- **Categoría:** UI/UX, Accesibilidad & Sistema de Temas | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog (Candidato Sprint 9; relacionado con PB-052)`
- **Alcance:** Sin agregar más paletas de color, definir niveles claros de elevación/superficie, bordes e inputs (fondo base vs tarjeta vs bloque anidado vs elemento activo) en Modo Oscuro y Claro, comenzando por el creador de Combos/Packs y formularios complejos donde los bloques actuales se ven planos o con exceso de blanco/azul uniforme.

---

<a id="pb-090"></a>
### PB-090 [CORE/FINANCE/INV] [RESILIENCIA]: Idempotencia Transversal (`Idempotency-Key`) en Caja, Inventario y Pagos de Suscripción
- **Categoría:** Core, Finanzas, Inventario & Backoffice | **Prioridad:** `P2 - Media` | **Estado:** `En Backlog (Candidato Sprint 10)`
- **Alcance:** Extender el principio de idempotencia ya aplicado en `OrderServiceImpl` (`clientTransactionId`) hacia endpoints mutantes de alto impacto financiero o de inventario (apertura/cierre de caja, ajustes de stock/lotes y registro de pagos de suscripción), evaluando adopción puntual vs mecanismo `Idempotency-Key` reutilizable sin añadir fricción innecesaria.

---

<a id="pb-097"></a>
### PB-097 [GYM/CRM] [NEGOCIO]: Módulo de Control y Seguimiento Fitness de Socios (Salud, Peso y Medidas)
- **Prioridad:** `P2 - Media`
- **Estado:** `En Backlog (Candidato Sprint 10+)`
- **Alcance:** Evolucionar la especialización `customer_fitness_profiles` del vertical Gimnasio hacia un módulo dedicado de seguimiento físico y de salud del socio: historial cronológico de peso, medidas corporales, IMC/porcentaje graso, metas, seguimiento de avances y notas de entrenadores, sin ensuciar la tabla transversal `customers`.

---

<a id="pb-098"></a>
### PB-098 [FRONTEND/OFFLINE] [ARQ]: Evolución a PWA Completa (Service Worker, App-Shell y Sincronización Offline de Alto Volumen)
- **Prioridad:** `P2 - Media`
- **Estado:** `En Backlog (Candidato Sprint 10+)`
- **Alcance:** Incorporar el stack completo de **Progressive Web App (PWA)** (Angular Service Worker, `manifest.webmanifest`, instalabilidad en escritorio/tablet/móvil, caché de App-Shell y estrategia estructurada de sincronización bidireccional/resolución de conflictos sobre Dexie.js para volúmenes mayores de catálogo, clientes y eventos offline de POS/asistencia).
