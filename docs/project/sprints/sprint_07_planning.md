---
title: "Sprint 7 Planning: Estabilización UAT, Acceso sin Slug, Rediseño Catálogo/Menús, Inventario Desacoplado, Precios Avanzados y Reportería en Texto"
category: "sprints"
sprint: 7
status: "completed"
tags:
  - sprints
  - planning
  - sprint-7
  - catalog
  - inventory
  - pricing
  - reporting
  - auth
last_updated: "2026-11-20"
---

# 🚀 Sprint 7 Planning — Estabilización UAT, Acceso sin Slug, Catálogo/Menús, Inventario Desacoplado, Precios y Reportería en Texto

> **Estado del Sprint:** `COMPLETADO Y CERRADO (17/17 tareas finalizadas y certificadas)`  
> **Histórico de Tareas Cerradas:** [`sprint_07_backlog.md`](./sprint_07_backlog.md)  
> **Backlog de Ejecución:** [`docs/tasks.md`](../../tasks.md)  
> **Siguiente Sprint Planificado:** [`sprint_08_planning.md`](./sprint_08_planning.md)  
> **Objetivo del Sprint:** Cerrar bugs bloqueantes detectados en UAT (`PB-077`, `PB-078`), desacoplar la infraestructura OCI (`PB-068`), eliminar la fricción del `tenant_slug` (`PB-082`) y construir las bases estructurales desacopladas de **Catálogo/Combos/Menús (`PB-061`, `PB-079`, `PB-063`)**, **Inventario agnóstico y carga en lote (`PB-071`, `PB-070`)**, **Motor de Precios Condicionales y Precios Libres (`PB-073`, `PB-074`)** y **Motor de Plantillas de Reportes en Texto (`PB-075`, `PB-080`)**, dejando el terreno listo para Multi-Rubro, Hardware ESC/POS, Guía Inicial y Release en Sprint 8.

---

## 🧭 Grafo de Dependencias y Olas de Ejecución (`TASK-701`–`TASK-717`)

```mermaid
flowchart TD
    subgraph OLA1["Ola 1 — Bugs Bloqueantes, Higiene UI, Infra OCI & Acceso"]
        direction LR
        T701["TASK-701 (PB-077)\nBug Devolución amount"]
        T702["TASK-702 + TASK-703\nBotón POS + Dark Mode BO"]
        T704["TASK-704..706\nInfra OCI + Lifecycle + Branding"]
        T707["TASK-707 (PB-082)\nAcceso sin fricción tenant_slug"]
    end

    subgraph OLA2["Ola 2 — Núcleo Catálogo, Combos, Menús y Offline"]
        T708["TASK-708 (PB-061)\nCategorías en Combos + FULL_CATALOG"] --> T709["TASK-709 (PB-078)\nCombo embebido + Toasts + Auto-código"]
        T708 --> T710["TASK-710 (PB-079/050)\nPlatos | Menús | Insumos + Menú/Día"]
        T709 --> T711["TASK-711 (PB-063)\nParámetros + InventoryStrategy + Dexie"]
        T710 --> T711
    end

    subgraph OLA3["Ola 3 — Inventario Desacoplado y Compras en Lote"]
        T712["TASK-712 (PB-071)\nDesacoplar modules.inventory + Sync Insumos"] --> T713["TASK-713 (PB-070)\nCarga múltiple/lote + Bitácora + Costo base"]
        T710 -. "Pestaña Insumos usa puente" .-> T712
    end

    subgraph OLA4["Ola 4 — Precios Condicionales, Descuentos y Precio Libre"]
        T714["TASK-714 (PB-073)\nPrecios condicionales + Descuentos ítem/total"] --> T715["TASK-715 (PB-074)\nPrecio libre RBAC + Precio base almacén"]
        T713 -. "Provee costo base unitario" .-> T715
    end

    subgraph OLA5["Ola 5 — Reportería en Texto y Finanzas"]
        T716["TASK-716 (PB-075)\nFix Rollo + Plantillas Texto + Reimpresión"]
        T717["TASK-717 (PB-080)\nFinanzas: Modal Resumen vs Vista Detalle"]
        T716 -. "Reimpresión en detalle" .-> T717
    end

    OLA1 --> OLA2
    OLA2 --> OLA3
    OLA3 --> OLA4
```

---

## 📋 Mapa de Tareas del Sprint 7 (`17` Tareas en `5` Olas)

| Ola | Tarea | PB Origen | Modo de Ejecución | Resumen |
| :---: | :---: | :---: | :---: | :--- |
| **1** | **TASK-701** | `PB-077` | Directo | Bug devolución POS `{amount=El monto es obligatorio}` en cola remota |
| **1** | **TASK-702** | `PB-081` | Directo | Auditar y limpiar botón vacío *"Opciones del turno"* en POS |
| **1** | **TASK-703** | `PB-069` | Directo | Corregir contraste en modo oscuro en Backoffice (Observabilidad/Nav) |
| **1** | **TASK-704** | `PB-068` | Directo | Extraer `caddy`/`dozzle` a `docker/docker-compose.infra.yml` vs `prod.yml` |
| **1** | **TASK-705** | `PB-025` *(ex `TASK-641`)* | Directo | Activar Lifecycle Policy (`> 30d`) en `erp-db-backups` OCI |
| **1** | **TASK-706** | `PB-003` *(ex `TASK-642`)* | Directo | Título y branding dinámico (`Tecton`) en `platform_settings` |
| **1** | **TASK-707** | `PB-082` | **Co-Diseño Rápido** | Acceso transparente sin fricción de `tenant_slug` (retrocompatible) |
| **2** | **TASK-708** | `PB-061` *(ex `637/638`)* | **Co-Diseño Rápido** | Categorías reales (`0..*`) en combos dinámicos, complementos y `FULL_CATALOG` |
| **2** | **TASK-709** | `PB-078` | Directo | Notificaciones sobre modales, vista embebida de Combo y auto-código por categoría |
| **2** | **TASK-710** | `PB-079` + `PB-050` | Directo | Catálogo (`Platos`, `Menús`, `Insumos`), menú/día de semana, cupos/precios y apertura |
| **2** | **TASK-711** | `PB-063` *(ex `TASK-640`)* | Directo | Cableado de parámetros restantes, `InventoryStrategy` UI y Dexie Combos/Menús |
| **3** | **TASK-712** | `PB-071` *(ex `TASK-636`)* | **Co-Diseño Rápido** | Rediseño y desacoplamiento total de `modules.inventory` + Sync `Insumos ↔ Stock` |
| **3** | **TASK-713** | `PB-070` | Directo | Carga múltiple/en lote de stock desde facturas/notas + bitácora de cargas |
| **4** | **TASK-714** | `PB-073` | **Co-Diseño Rápido** | Precios condicionales por combinación + descuentos granulares (ítem y total) |
| **4** | **TASK-715** | `PB-074` | Directo | Reasignación libre de precios por cajero (RBAC/config) + precio base almacén |
| **5** | **TASK-716** | `PB-075` | **Co-Diseño Rápido** | Fix hoja carta $\rightarrow$ rollo + motor declarativo de plantillas texto + reimpresión Finanzas |
| **5** | **TASK-717** | `PB-080` | Directo | Finanzas: *"Resumen"* sintetizado en modal vs *"Ver detalle"* en vista completa |

---

## 🧪 Estrategia de Calidad y Pruebas Inteligentes (Optimización de Tokens y Valor Real)

- **Migraciones Flyway Preasignadas Secuencialmente** (migración actual: `V24` $\rightarrow$ reservar `V25+` sin colisiones entre olas).
- **Pruebas de Alto Valor (Sin Redundancia):**
  - Priorizar invariantes de negocio críticas (cálculo de totales/descuentos, concurrencia de cupos, aislamiento `tenant_id`/`branch_id`, `RestaurantModularityTests`, flujo de devolución/cola remota, resolución de combos dinámicos y sync Dexie) en lugar de tests triviales de getters/setters o duplicados.
  - Ejecutar Quality Gates por ola/bloque (`./mvnw clean test`, `npm run lint && npm test -- --watch=false`, `backoffice-frontend` lint/test/build) y consolidar regresión E2E al cierre del sprint.
