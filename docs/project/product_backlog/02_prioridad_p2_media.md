---
title: "Product Backlog Vivo: Prioridad P2 (Media Prioridad)"
category: "product-backlog"
priority: "P2"
tags:
  - backlog
  - p2
  - medium-priority
  - architecture
  - ux
last_updated: "2027-01-02"
status: "active"
---

# 🟡 Product Backlog Vivo — Prioridad P2 (Media Prioridad)

> [!NOTE]
> **Definición de Prioridad P2:** Evoluciones funcionales de segunda ola, resiliencia transversal, estándares fiscales, presencia web/marketing y deuda arquitectónica no bloqueante.  
> **Histórico Archivado:** Los ítems P2 completados hasta el Sprint 9 (`PB-008`, `PB-036`, `PB-040`, `PB-045`, `PB-048`, `PB-050`, `PB-059`, `PB-069`, `PB-076`, `PB-080`, `PB-081`, `PB-084`) residen cerrados en [`docs/project/sprints/README.md`](../sprints/README.md).  
> ⬅️ **Navegación:** [Índice por Iniciativas](./README.md) | [Prioridad P0](./00_prioridad_p0_critica.md) | [Prioridad P1](./01_prioridad_p1_alta.md) | [Prioridad P3](./03_prioridad_p3_baja_futuro.md)

---

## Índice de Hitos P2 Pendientes

| Hito (`PB`) | Iniciativa | Título del Hito / Feature | Estado |
| :--- | :---: | :--- | :--- |
| **PB-124** | `INI-05` | Mejoras y casos poco frecuentes tras la salida a producción | `En Backlog` |
| **PB-097** | `INI-01` | Control y Seguimiento Fitness de Socios (Salud, Peso y Medidas) | `En Backlog` |
| **PB-098** | `INI-01` | Evolución a PWA Completa (Service Worker, App-Shell y Sync Offline Alto Volumen) | `En Backlog` |
| **PB-082** | `INI-01` | Acceso Multi-Tenant Avanzado sin Slug (Subdominios Wildcard / Discovery Email) *(bajado desde P0)* | `En Backlog` |
| **PB-014** | `INI-02` | Polimorfismo e Inyección Dinámica del Strategy Pattern en Kardex | `En Backlog` |
| **PB-090** | `INI-03` | Idempotencia Transversal (`Idempotency-Key`) en Caja, Inventario y Suscripciones | `En Backlog` |
| **PB-006** | `INI-03` | Desacoplamiento y Compatibilidad Multi-Motor SQL | `En Backlog` |
| **PB-013** | `INI-03` | Evolución a Modelo de Dominio Rico (`Rich Domain Model`) en Entidades Transaccionales | `En Backlog` |
| **PB-015** | `INI-03` | Extracción de Generador de Secuencia Diaria de Órdenes (`SRP` en POS) | `En Backlog` |
| **PB-007** | `INI-04` | Facturación Electrónica Oficial | `En Backlog` |
| **PB-064** | `INI-04` | Separación de Dominios (`app.` vs raíz) y Aislamiento de Reputación Email | `En Backlog` |
| **PB-065** | `INI-04` | SEO Técnico (`sitemap.xml`, `robots.txt`, Search Console) e Imagen Open Graph (`1200×630`) | `En Backlog` |
| **PB-066** | `INI-04` | Analítica de Producto para Embudo de Onboarding y Detección de Fricción | `En Backlog` |
| **PB-067** | `INI-04` | Gobernanza de Cookies, Banner Simétrico (Aceptar/Rechazar) y Carga Diferida | `En Backlog` |

---

## Detalle de Hitos P2 Pendientes

<a id="pb-124"></a>
### PB-124 [`INI-05`] [OPERACIÓN/UX]: Mejoras y casos poco frecuentes tras la salida
- **Iniciativa:** `INI-05` — Operación en Producción
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Opciones de cada pendiente:** §5 del [corte de producción](../sprints/sprint_11_corte_produccion.md). Las marcadas son recomendación; se deciden al tomar la tarea.
- **Tareas registradas:**
  - **TASK-1118 [INVENTORY/CATALOG/AUTO-PARAM] [BACKEND/FRONTEND] *(retenida en Sprint 11)*:** Evaluar e implementar **Opción C** parametrizable por empresa (`inventory.auto_publish_merchandise_to_catalog`, default `false` para restaurantes y activable en gimnasios/retail).
  - **TASK-1148 [COMPENSATION] [ANÁLISIS] *(sprint futuro)*:** Evaluar qué hacer cuando hay que corregir un ingreso de un período ya pagado (ajuste compensatorio en el siguiente corte, reapertura o dejarlo bloqueado), incluyendo si los cortes pendientes de pago deben bloquear. Hoy queda bloqueado; workaround: línea de bono o descuento en el siguiente corte.
  - **TASK-1151 [INVENTORY/FINANCE] [FULLSTACK] *(futura)*:** Permitir, por configuración, que un cajero con turno individual se sume a un mostrador ya ocupado y quede compartido. Hoy sin mostrador libre no puede abrir turno.
  - **TASK-1152 [FINANCE] [BACKEND] *(futura, sin prioridad)*:** Impedir con un índice único que dos turnos propios abiertos en el mismo instante tomen el mismo mostrador. Decidido (01/01/2027): es casi improbable y por ahora se deja así.
  - **TASK-1140 [ANÁLISIS] *(Sprint 12, solo por decidir)*:** Casos no especificados hallados en el Sprint 11. No implementar sin decisión del usuario:
    - Plan muy corto recuperado tarde: la membresía nace vencida (media). Workaround: `gym.recovered_subscription_start` en fecha de recuperación.
    - Venta sin descontar, contada y luego anulada: el stock queda corto (baja). Workaround: registrar la entrada como sobrante.
    - Colaborador con turnos cruzados en dos sucursales, sin aviso (baja, o media si comparten personal). Workaround: filtrar por colaborador en cada sucursal.
    - Etiquetas que se salen de la tarjeta en la vista semanal de Horarios (baja). Workaround: Vista Cronológica.
- **Sin tarea todavía:**
  - Se puede archivar una disciplina usada en un plan. Recomendado: avisar al archivar.
  - Ventanas emergentes en Catálogo, Menús del día, Personal y Plantillas (`BUG-1108`). Recomendado: revisarlas al trabajar cada módulo.
  - Cierre sin haber verificado el mostrador al abrir. Recomendado: dejarlo así.
  - Una venta sin conexión de un turno anterior aparece como sobrante. Recomendado: revisarlo en el historial.
  - Supervisor que vende en el turno de otro. Recomendado: dejarlo así.
  - Reposición: cuándo se ofrece y de qué almacén se toma. Recomendado: dejarlo así.
  - **Decidido el 02/01/2027: queda en backlog** (baja a media): si entra un producto al mostrador mientras se cierra el turno (traslado o descuento atrasado), el cierre avisa que falta contarlo, pero la lista en pantalla no lo muestra. *Sin código:* volver atrás y abrir de nuevo el cierre. Alternativa: recargar la lista al recibir ese aviso (recomendada).

---

<a id="pb-097"></a>
### PB-097 [`INI-01`] [GYM/CRM]: Control y Seguimiento Fitness de Socios (Salud, Peso y Medidas)
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Evolucionar `customer_fitness_profiles` hacia un módulo dedicado de seguimiento físico y de salud: historial cronológico de peso, medidas corporales, IMC/porcentaje graso, metas, seguimiento de avances y notas de entrenadores, sin contaminar la tabla transversal `customers`. *(Puede elevarse en `PB-099` si entra en las observaciones prioritarias del cliente).*

---

<a id="pb-098"></a>
### PB-098 [`INI-01`] [FRONTEND/OFFLINE]: Evolución a PWA Completa (Service Worker, App-Shell y Sync Offline Alto Volumen)
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Angular Service Worker, `manifest.webmanifest`, instalabilidad en escritorio/tablet/móvil, caché de App-Shell y sincronización bidireccional/resolución de conflictos sobre Dexie.js para volúmenes mayores de catálogo, clientes y eventos offline de POS/asistencia.

---

<a id="pb-082"></a>
### PB-082 [`INI-01`] [AUTH/UX]: Acceso Multi-Tenant Avanzado sin Slug (Subdominios Wildcard / Discovery Email)
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P2 - Media` *(degradado desde P0 al cubrirse el flujo diario con `/t/:slug` y caché local del último negocio)*
- **Estado:** `En Backlog`
- **Alcance Restante:**
  1. **Subdominios Wildcard (`<slug>.app.tudominio.com`):** detección automática desde `Host` con DNS + TLS wildcard en Caddy.
  2. **Descubrimiento por Email (`Tenant Discovery`):** login sin empresa mediante correo único global (con selector visual si pertenece a múltiples negocios), manteniendo `tenantIdentifier` como fallback retrocompatible.

---

<a id="pb-014"></a>
### PB-014 [`INI-02`] [INVENTORY/ARQ]: Polimorfismo e Inyección Dinámica del Strategy Pattern en Kardex
- **Iniciativa:** `INI-02` — Inventario Independiente, Abastecimiento y Costos Multi-Rubro
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Inyección dinámica de estrategias mediante `Map<InventoryDeductionMode, DeductionStrategy>`, garantizando Principio Abierto/Cerrado (OCP). *(Evaluar su integración directa dentro de `PB-100`).*

---

<a id="pb-090"></a>
### PB-090 [`INI-03`] [CORE/FINANCE/INV]: Idempotencia Transversal (`Idempotency-Key`) en Caja, Inventario y Suscripciones
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Extender el principio de idempotencia ya aplicado en `OrderServiceImpl` (`clientTransactionId`) hacia endpoints mutantes de alto impacto financiero o de inventario (apertura/cierre de caja, ajustes de stock/lotes y registro de pagos de suscripción).

---

<a id="pb-006"></a>
### PB-006 [`INI-03`] [CORE/ARQ]: Desacoplamiento y Compatibilidad Multi-Motor SQL
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Abstracción de dialectos relacionales en consultas JPA manteniendo estándar ANSI SQL para portabilidad futura.

---

<a id="pb-013"></a>
### PB-013 [`INI-03`] [CORE/DDD]: Evolución a Modelo de Dominio Rico (`Rich Domain Model`) en Entidades Transaccionales
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Encapsulamiento de invariantes transaccionales dentro de agregados (`Order`, `CashShift`, etc.) evitando dispersión en servicios extensos.

---

<a id="pb-015"></a>
### PB-015 [`INI-03`] [POS/ARQ]: Extracción de Generador de Secuencia Diaria de Órdenes (`SRP` en POS)
- **Iniciativa:** `INI-03` — Rendimiento, Capacidad de Infraestructura, Seguridad y Resiliencia
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Delegación de correlativos diarios (`T-1001`) a un servicio atómico especializado seguro ante alta concurrencia.

---

<a id="pb-007"></a>
### PB-007 [`INI-04`] [POS/FISCAL]: Facturación Electrónica Oficial
- **Iniciativa:** `INI-04` — Inteligencia Financiera, Cumplimiento Fiscal y Presencia Digital SaaS
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Emisión de facturas electrónicas oficiales con firma digital, QR tributario y contingencia offline ante servicios de impuestos nacionales.

---

<a id="pb-064"></a>
### PB-064 [`INI-04`] [INFRA/DOMINIOS]: Separación de Dominios (`app.` vs raíz) y Aislamiento de Reputación Email
- **Iniciativa:** `INI-04` — Inteligencia Financiera, Cumplimiento Fiscal y Presencia Digital SaaS
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Landing comercial en dominio raíz y app operativa en subdominio `app.`, con subdominios SPF/DKIM/DMARC separados para correo transaccional vs marketing.

---

<a id="pb-065"></a>
### PB-065 [`INI-04`] [WEB/SEO]: SEO Técnico (`sitemap.xml`, `robots.txt`, Search Console) e Imagen Open Graph (`1200×630`)
- **Iniciativa:** `INI-04` — Inteligencia Financiera, Cumplimiento Fiscal y Presencia Digital SaaS
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** `sitemap.xml`, `robots.txt`, registro en Google Search Console e imagen `og:image` `1200×630` px con metaetiquetas sociales.

---

<a id="pb-066"></a>
### PB-066 [`INI-04`] [ANALYTICS/UX]: Analítica de Producto para Embudo de Onboarding y Detección de Fricción
- **Iniciativa:** `INI-04` — Inteligencia Financiera, Cumplimiento Fiscal y Presencia Digital SaaS
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Instrumentar eventos clave del embudo desde el registro hasta la primera venta POS evaluando opciones *privacy-first / cookieless*.

---

<a id="pb-067"></a>
### PB-067 [`INI-04`] [PRIVACY/COMPLIANCE]: Gobernanza de Cookies, Banner Simétrico (Aceptar/Rechazar) y Carga Diferida
- **Iniciativa:** `INI-04` — Inteligencia Financiera, Cumplimiento Fiscal y Presencia Digital SaaS
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Carga estrictamente diferida tras consentimiento explícito con botones simétricos Aceptar/Rechazar (o exención documentada si se usa analítica *cookieless*).

---

<a id="pb-113"></a>
### PB-113 [`INI-01`] [ONBOARDING/CRM/CATALOG]: Carga Masiva de Datos Legacy vía CSV / Plantilla Estándar
- **Iniciativa:** `INI-01` — Plataforma Multi-Rubro, Vertical Gimnasio y Experiencia Operativa
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Herramienta de importación masiva (v1 enfocada en **Socios / Clientes** y extensible luego a **Productos** e **Inventario**) a partir de plantilla CSV estandarizada, con validación previa de duplicados (CI, SKU), reporte de filas rechazadas e inserción transaccional segura por empresa/sucursal.

---

<a id="pb-114"></a>
### PB-114 [`INI-05`] [OPS/DB]: Migración Única Controlada de Datos de Empresa (Staging $\rightarrow$ Producción)
- **Iniciativa:** `INI-05` — Salida a Producción (`Go-Live v1.0.0` — `tecton.work`)
- **Prioridad:** `P2 - Media` | **Estado:** `En Backlog`
- **Alcance:** Procedimiento y script controlado de exportación/importación única por `tenant_id` desde la base de datos de **Staging** hacia **Producción**, para empresas que hayan cargado volumen real de datos durante pruebas previas al corte Go-Live.
