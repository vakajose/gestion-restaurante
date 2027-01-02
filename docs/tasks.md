---
title: "Tablero Activo de Ejecución — Sprint 11"
category: "tasks"
sprint: 11
status: "active"
tags:
  - tasks
  - sprint-11
  - execution
  - short-releases
last_updated: "2027-01-02"
---

# 🚀 Tablero Activo — Sprint 11 (`TASK-11XX` / `BUG-11XX`)

> **Rama Base:** `develop` *(Sprint 10 `v1.0.0` archivado en [`sprint_10_backlog.md`](./project/sprints/sprint_10_backlog.md))*  
> **Enfoque desde el 02/01/2027:** salida a producción con almacenes y mostrador. En este tablero solo quedan abiertas las tareas del [corte P0](./project/sprints/sprint_11_corte_produccion.md); el resto está en el Product Backlog.  
> **Especificaciones Sprint 11:** [`sprint_11_multidiscipline_compensation_proposal.md`](./project/sprints/sprint_11_multidiscipline_compensation_proposal.md) · [`sprint_11_client_uat_and_warehouse_design.md`](./project/sprints/sprint_11_client_uat_and_warehouse_design.md)  
> **Product Backlog:** [`docs/project/product_backlog/README.md`](./project/product_backlog/README.md)

---

## 📋 Reglas de Trabajo del Sprint 11 (Post-`/learn` Sprint 10)

1. **Short Releases Funcionales + `RC Freeze`:** Entregas cortas y enfocadas; al cortar `v1.1.x-rc.1` se congela alcance funcional (solo fixes P0 de release/CI/seguridad) y se corre `./scripts/security/run-security-scan.sh --quick` antes de etiquetar.
2. **TDD Estricto (`/ub-mode`) y Tests TZ-Safe:** `Red → Green → Refactor` con comportamiento observable, cero pruebas falsas y fechas/ventanas relativas a `branches.timezone`.
3. **Cierre Atómico:** Al concluir cada tarea, marcar `[x]` aquí, actualizar [`inventario_de_pruebas.md`](./testing/inventario_de_pruebas.md) si cambia cobertura y ejecutar **commit local atómico** (`git push` prohibido sin orden directa).

---

## 🚦 Corte de salida a producción (P0)

> Confirmado el 02/01/2027: se sale **con almacenes y mostrador**. Detalle, opciones y motivos en [`sprint_11_corte_produccion.md`](./project/sprints/sprint_11_corte_produccion.md).
> **Orden sugerido:** `P0-7` → `P0-2` → `P0-3` → el día de la salida `P0-4`, respaldo, despliegue (con `P0-1`), `P0-5` y `P0-6`.

- [ ] **P0-1 · `TASK-1144` / `TASK-1145` [DEVSECOPS] — Seguridad de los servidores:** aplicar en `VM 1` y `VM 2` las imágenes actualizadas y el bloqueo de rutas internas. `VM 2` con respaldo verificado y aprobación previa. Solo por orden del usuario.
- [ ] **P0-2 · TASK-1155 [DEVOPS] — Respaldo y ensayo de la actualización:** restaurar una copia del respaldo real, actualizarla a la versión nueva y comprobar stock, Kardex, pedidos y turnos; guardar otro respaldo justo antes de actualizar producción.
- [ ] **P0-3 · TASK-1156 [QA/UAT] — Validación con el caso real:** recorrer con el cliente abrir jornada, abrir turno, vender, contar, cerrar y supervisar.
- [ ] **P0-4 · TASK-1157 [OPERACIÓN] — Actualizar con todo cerrado:** antes de actualizar, fuera de horario, cerrar los turnos y resolver los gastos pendientes.
- [ ] **P0-5 · TASK-1158 [OPERACIÓN] — Permisos de los roles propios:** tras actualizar, asignar en *Roles* *Contar el Mostrador* y el acceso a *Supervisión* a quien corresponda.
- [ ] **P0-6 · TASK-1159 [OPERACIÓN] — Preparar el mostrador:** cargar el stock real y pasar al almacén lo que no se vende ni se usa en recetas; con caja por cajero, un mostrador para cada uno.
- [ ] **P0-7 · TASK-1160 [DEVOPS] — Controles previos a publicar:** cargar el secreto `OCI_VM1_KNOWN_HOSTS` en `staging` y `production` (`infra/oci/RUNBOOK_OCI_QA_STAGING.md` F1), pasar la rama a `develop`, análisis de seguridad, E2E y etiqueta `rc` en staging (primera ejecución en GitHub de los workflows nuevos).
  - **Hecho en local (02/01/2027):** análisis de seguridad completo sin hallazgos bloqueantes, backend 685 pruebas y SpotBugs, ERP 822, backoffice 48, pipeline y proxy, E2E 47/47 desde una base limpia, y paso a `develop` local.
  - El secreto `OCI_VM1_KNOWN_HOSTS` ya está cargado en `staging` y `production` (comprobado el 02/01/2027).
  - **Falta:** publicar `develop` y `release/sprint-11`, y etiquetar `v1.2.0-rc.1`.
- [x] **TASK-1154 [GESTIÓN]:** Corte funcional para la salida a producción y paso del resto al backlog. **✅ Confirmado y aplicado (02/01/2027).**
- [x] **BUG-1114 [CONFIGURATION] [BACKEND] (`P1`, *hallado en `TASK-1160`, ya presente en `develop`*):** Al cambiar un parámetro mientras había actividad, el valor anterior podía quedarse en caché hasta 5 minutos (por ejemplo, la política al agotarse seguía bloqueando ventas), y un cambio revertido podía quedarse como vigente. El caché se limpiaba antes de confirmar; ahora se limpia además al terminar la transacción. **✅ Cerrado (02/01/2027).**
- [x] **BUG-1115 [TESTING] [BACKEND] (`P2`, *hallado en `TASK-1160`*):** Dos pruebas contaban el mostrador sin esperar el descuento de la venta y fallaban en la corrida completa. **✅ Cerrado (02/01/2027).**

---

## 🛠️ Bloque A — Gate DevOps Pre-Siguiente Staging

- [x] **TASK-1123 [CI/CD/PIPELINES] [DEVOPS] *(prioridad antes del próximo despliegue a staging)*:** Auditar y unificar `ci.yml`, `cd-staging.yml` y `cd-production.yml`. **✅ Cerrado (31/12/2026):** staging prueba y construye solo los módulos cuyo contenido cambió; producción promueve por digest las imágenes `verified` de un `rc` idéntico, sin reconstruir; se quitó el CI por push a `main`; staging ya no toca el proxy de producción; SSH verifica el servidor; despliegues en una sola cola; caché en GHCR; actions fijadas por commit. Se corrigió que el healthcheck posterior al despliegue nunca se ejecutaba. Decidido: código distinto al probado o vulnerabilidad nueva al promover exigen un `rc` nuevo; la configuración del proxy se aplica con el despliegue de producción. **Antes del próximo `rc`:** cargar el secreto `OCI_VM1_KNOWN_HOSTS` en `staging` y `production` (`infra/oci/RUNBOOK_OCI_QA_STAGING.md` F1). Los workflows nuevos aún no se han ejecutado en GitHub.

---

## 🔴 Bloque B — Bugs Críticos y Observaciones UAT de la 1.ª Capacitación del Cliente

- [x] **BUG-1104 [FINANCE/AUTH/CASH-CONTROL] [FULLSTACK] (`P0 - CRÍTICO`):** Corregir brecha de integridad financiera en autorizaciones de caja (unifica las 2 notas de autorizaciones y gastos menores): (1) bloquear `CashShiftService.closeShift()` si existen `ShiftAuthorization` en estado `PENDING` para ese turno; (2) bloquear el cierre de jornada si existen `PENDING` en la sucursal; y (3) habilitar aprobación inmediata con **PIN de supervisor inline** en gastos menores y cola de autorizaciones sin salir de la sesión del cajero. **✅ Cerrado (Grupo 1): `V63`, motor de handlers, `approve-with-pin`, PIN inline en gastos y cola, bloqueo de cierre de turno y jornada (se retiró de `catalog` un cierre de jornada que lo eludía).**
- [x] **BUG-1105 [STAFF/COMPENSATION/UX] [FRONTEND] (`P1`):** Filtrar el dropdown de disciplinas en **Evaluación y Pagos** (`staff.component.html`) para mostrar únicamente las disciplinas que el colaborador seleccionado tiene asignadas en sus turnos/políticas, en lugar de desplegar todas las disciplinas del tenant. **✅ Cerrado (31/12/2026):** El filtro ofrece las disciplinas de sus turnos del período y de sus políticas vigentes. Si no se pueden consultar sus turnos, ofrece todas.
- [x] **BUG-1106 [CATALOG/UI/Z-INDEX] [FRONTEND] (`P1`):** Corregir la superposición de `<app-emoji-picker>` detrás del `<app-drawer>` al crear/editar categorías, aplicando posicionamiento `position: fixed` (`z-[9999]`) con clamp/flip en viewport (mismo patrón de `BUG-1103` y `TASK-1016`). **✅ Cerrado (Ola 0): utilitario compartido `anchored-popover` en emoji y column picker; la causa raíz era `animation-fill-mode: both` en `.tecton-tab-enter`.**
- [x] **BUG-1107 [POS/CASH-CONTROL/UX] [FRONTEND] (`P1`):** Extraer un único componente reutilizable de apertura de turno (eliminando la solicitud de Menú del Día en `/pos`, ya que la Lista de Ventas pertenece exclusivamente a la Jornada del administrador) y usarlo tanto en `/pos` como en `/cash-control`. **✅ Cerrado (Grupo 1): `<app-open-shift-drawer>` único en `/pos`, `/cash-control` y `/finance`, sin selector de menú.**
- [x] **BUG-1108 [COMPANY/USERS/DESIGN-SYSTEM] [FRONTEND] (`P1`):** Migrar **Empresa → Usuarios** (`users.component.html`) y **Roles** (`roles.component.html`) a Design System v3 (`<app-drawer pageDrawer>` con `z-index` correcto, retirando overlays `fixed inset-0 z-50` crudos) y auditar los `<app-modal>` / overlays de `catalog`, `cash-control`, `finance`, `daily-menus`, `staff` y `reporting-templates` para dejar modales solo en decisiones críticas. **✅ Cerrado (Ola 0: Usuarios y Roles; Grupo 1: auditados `cash-control` y `finance`; en modal quedan los cierres, anulaciones y consolidación, más dos vistas de detalle: venta en Caja y turno en Finanzas). La auditoría de modales de `catalog`/`daily-menus` queda en el Grupo 2 y la de `staff`/`reporting-templates` en el Grupo 3.**
- [x] **BUG-1110 [POS/REPORTING] [FRONTEND] (`P1`, *hallado en la verificación del Grupo 1*):** El ticket imprimía el identificador interno de la empresa cuando el usuario no podía leer su ficha. Tickets, resumen y acta de turno y reportes usan ahora `CompanyService.printableCompany()`: ficha completa, contexto de la empresa o nombre guardado en el equipo, en ese orden. El NIT solo sale si el usuario tiene `company:read`.
- [x] **TASK-1131 [TESTING/E2E] [QA] (`P2`, *hallado en la verificación del Grupo 1*):** Actualizar las pruebas E2E desfasadas: portada de Aplicaciones, chips del Topbar, ticket actual, guía sin foco destacado, Personal en lugar de Entrenadores y dirección obligatoria en delivery. La prueba de complementos prepara sus datos y ahora comprueba el total. Las capturas van a la carpeta temporal de Playwright.
- [x] **BUG-1112 [COMPENSATION/REPORTS] [BACKEND] (`P1`, *hallado en `TASK-1131`*):** El reporte de comisiones respondía error 500 en PostgreSQL por los filtros de fecha de `StaffSettlementBatchRepository.searchBatches`. H2 los acepta, por eso solo lo detecta la E2E.
- [x] **BUG-1111 [INVENTORY] [BACKEND] (`P1`, *hallado en la verificación de `TASK-1137`*):** Con ventas simultáneas, algunas no descontaban inventario. Causas: el stock se leía antes de bloquearlo, el total de la empresa no se bloqueaba entre sucursales y los pedidos con varios productos se bloqueaban entre sí. Verificado en PostgreSQL 19: 65 ventas simultáneas, 65 descuentos.
- [x] **TASK-1138 [INVENTORY/SUBSCRIPTIONS/OUTBOX] [FULLSTACK + STITCH] (`P1`, *hallado en `BUG-1111`*):** Reintentar descuentos y membresías fallidos, sin aplicar una venta dos veces y sin recuperar las fallas anteriores. Incluye `V65`, el parámetro `gym.recovered_subscription_start`, **Kardex y Bajas → Ventas sin descontar** y **Observabilidad → Procesos Fallidos**. Diseño: [especificación](project/sprints/sprint_11_failed_event_recovery_design.md) y [ADR-0046](adr/0046_failed_event_recovery.md).
- [x] **BUG-1109 [SCHEDULING/CALENDAR] [BACKEND/FRONTEND] (`P1`):** Corregir el cálculo de `hasOverlap` (badge `SOLAPAMIENTO`) en `ScheduleCalendarProjector.java`: marcar conflicto únicamente cuando dos turnos con horarios cruzados comparten el **mismo colaborador (`assignedStaffId`)** o el **mismo salón (`spaceId`)**, exponiendo el motivo claro (`COACH_CONFLICT` / `SPACE_CONFLICT`) y dejando sin falsa alarma las disciplinas en salones y coaches separados. **✅ Cerrado (31/12/2026):** `CalendarShiftDto.overlapReasons` indica `COACH_CONFLICT` y/o `SPACE_CONFLICT`, y la pantalla dice qué se comparte. El cálculo de pagos no cambia.
- [x] **TASK-1126 [CASH-CONTROL/FINANCE/RBAC] [FULLSTACK] (`P1`):** Permitir al cajero consultar su **histórico de cierres de caja propios** sin otorgarle acceso total a `/finance`: reforzar en backend (`CashShiftService.getShiftsHistory`) que roles sin `finance:shifts_supervisor`/`finance:reports` solo consulten `cashierId = currentUserId()` con paginación real, y agregar la pestaña **"Mis Turnos"** paginada (`<app-table-pagination>`) en `/cash-control`. **✅ Cerrado (Grupo 1): alcance propio en backend, `GET /finance/shifts/mine` paginado y pestaña **Mis Turnos**.**
- [x] **TASK-1145 [DEVSECOPS/INFRA] (`P2`, *hallado en `TASK-1144`*):** Los bloqueos de rutas sensibles, subidas no válidas y `/actuator` de `http_hardening` no se aplicaban en los sitios que enrutan con `handle` (ERP y backoffice, también en staging y `testing-local`), porque Caddy evalúa `handle` antes que `respond`. Se corrige con `order respond before handle` en `Caddyfile.cloud` y `Caddyfile.testing-local`; el enrutamiento restante no cambia. Prueba: `./scripts/ci/tests/caddy-hardening.test.sh`. **✅ Cerrado en el repositorio (31/12/2026).**
  - Falta en las VM (llega con el siguiente despliegue, que copia `docker/` y recrea Caddy): seguimiento en `P0-1`.

---

## 🔴 Bloque C — Control y Compensación Multidisciplina (`PB-120` / `ADR-0041`)

- [x] **BUG-1113 [GYM/SUBSCRIPTIONS] [FULLSTACK] (`P1`, *hallado en `TASK-1125`, ya presente*):** El formulario de planes envía el alcance `MULTI_BRANCH` ("Multisucursal Seleccionada") y el backend solo admite `SELECTED_BRANCHES`, así que guardar ese plan falla. **✅ 31/12/2026:** el formulario usa `SELECTED_BRANCHES`, con prueba que elige la opción en pantalla.

- [x] **TASK-1147 [COMPENSATION/GYM] [FULLSTACK] (`PB-120`, *decisiones sobre los casos de `TASK-1125`*):** Al guardar un plan existente con disciplinas cambiadas se avisa y se ofrece crear un plan nuevo con otro nombre, desactivando (sin archivar) el original, o cambiar el mismo. Un ingreso de un período pagado se muestra con aviso y no se puede ajustar. **✅ 31/12/2026.**
  - Las reglas de venta y alta pasan al plan nuevo solo si el original se desactiva; si no, se quedan en él, para que una venta no active dos planes.
  - "Período pagado": existe un corte **Pagado** que cubre ese día de un colaborador con turno ese día en alguna disciplina del plan. Un corte **Pendiente de pago** no bloquea.

- [x] **TASK-1124 [COMPENSATION/SCHEDULING/GYM] [ARQ/SDD] (`PB-120`, `PB-109`, `PB-110`, [`ADR-0041`](./adr/0041_staff_scheduling_and_operational_compensation.md)):** Especificación arquitectónica v4 consolidada y diagramas para **Planes Multi-Disciplina ($1..N$ agnóstico)**, **horarios en el contrato (`customer_subscription_schedules`)**, tabla hija `1:N` **`attendance_discipline_attributions`** (sin alterar `attendance_logs`), **Arquitectura Hexagonal estricta + regla ArchUnit**, ejecución síncrona, **Strategy + Chain of Responsibility configurable** (`OPERATOR_OVERRIDE`, `PREFERRED_SCHEDULE_MATCH`, `PRIORITY_CASCADE` con tolerancia `[-pre, +post]` y sub-ordenamiento desacoplado), **`DISCIPLINE_SPLIT` (`0%–100%` + alerta pre-vuelo)**, **`DAILY_BUDGET_SPLIT`/`UNCAPPED`**, **Glosario SSOT 100% español** y **UX progresiva en 2 niveles**. Ver [`sprint_11_multidiscipline_compensation_proposal.md`](./project/sprints/sprint_11_multidiscipline_compensation_proposal.md).
- [x] **TASK-1125 [COMPENSATION/SCHEDULING/GYM] [FULLSTACK + STITCH] (`PB-120`, *implementación de `TASK-1124`*):** **(1) Prototipado obligatorio en Google Stitch** de las vistas/drawers (Políticas de Pago 2 niveles, Disciplinas/Reparto del Plan con alerta pre-vuelo, Horarios del Contrato y Ajuste de Operador con etiquetas 100% en español); **(2) Backend Hexagonal estricto** (`domain/` puro + ArchUnit + Flyway: `membership_plan_disciplines`, `customer_subscription_schedules`, `attendance_discipline_attributions` `1:N` y permiso `compensation:override_attendance`, `AttributionPipeline` + 3 estrategias, deduplicación por `(socio, disciplina)`, `DISCIPLINE_SPLIT` y `DAILY_BUDGET_SPLIT`/`UNCAPPED`); y **(3) UI ERP** (`/subscriptions/plans`, `/subscriptions/reception`, `/staff`).
  - Prototipos validados el 31/12/2026 (especificación §5.3). La regla de atribución es una por sucursal, fuera de las políticas (§3.2).
  - **✅ Implementado el 31/12/2026** (`V67`, backend hexagonal e interfaz). Sin E2E propia (la suite existente pasa `47/47`); la disciplina de los ingresos se calcula al consultar, y solo se guardan los ajustes manuales.
  - Decidido: orden de llegada y paquetes por sesiones se mantienen como en la especificación; las disciplinas libres valen durante todo el turno; los planes de varias sucursales admiten solo disciplinas comunes a todas (workaround; falta evaluar qué conceptos suben a nivel de empresa).
  - El tope diario (`DAILY_BUDGET_SPLIT`/`UNCAPPED`) solo aplica a "Dividir entre días o sesiones asignados al plan".
  - Decidido (31/12/2026): aviso y clonado al cambiar disciplinas, y bloqueo del ajuste en períodos pagados (`TASK-1147`).
  - Sin decidir (bajo-medio): se puede archivar una disciplina usada en un plan. Workaround: revisar los avisos del reparto antes de archivar.

---

## 🟠 Bloque D — Almacenes (Almacén vs. Mostrador), Cuadre de Turno, Autorizaciones Unificadas y Auto-Publish (`PB-122`)

- [x] **TASK-1127 [INVENTORY/FINANCE/AUTH] [ARQ/SDD] (`PB-122`, `PB-053`, `PB-033`):** Especificación SDD congelada para: (1) **$N$ Almacenes por sucursal** (`inventory_warehouses`: `STORAGE` Almacén vs. `COUNTER` Mostrador con seed automático y migración cero-downtime de todo stock existente hacia `COUNTER`); (2) **Cuadre de Inventario por Turno de Cajero** (invitación guiada opcional por defecto + parámetro booleano `inventory.require_counter_count_on_shift_close`, `cash_shift_id` en Kardex y `SHIFT_HANDOVER` en `inventory_count_sessions`); y (3) **Motor Unificado de Autorizaciones** (`Strategy/Handler` + `AuthorizationApprovedEvent` en pestaña única de Caja con `WAREHOUSE_EXTRACTION` y PIN inline). Ver [`sprint_11_client_uat_and_warehouse_design.md`](./project/sprints/sprint_11_client_uat_and_warehouse_design.md).
- [x] **TASK-1128 [INVENTORY/FINANCE/AUTH] [FULLSTACK + STITCH] (`PB-122`, *implementación de `TASK-1127`*):** **(1) Prototipado obligatorio en Google Stitch** (gestión de almacenes, pestaña unificada de Autorizaciones en Caja con extracción Almacén → Mostrador y flujo guiado de Cuadre de Mostrador por Turno, 100% español); **(2) Backend** (`inventory_warehouses`, migración stock a `COUNTER`, `kardex_movements.warehouse_id`/`cash_shift_id`, `inventory.require_counter_count_on_shift_close`, `AuthorizationActionHandler` + `AuthorizationApprovedEvent` para `WAREHOUSE_EXTRACTION`); y **(3) UI ERP** (`/inventory`, `/cash-control`, `/catalog`).
  - **✅ Completada el 01/01/2027** en commits locales, sin publicar. Prototipos en Stitch solo para las primeras etapas, por indicación del ingeniero.
- [x] **TASK-1139 [CORE/ARQ] [BACKEND] (`PB-122`):** Excepciones de negocio en Java puro. Indican el tipo de problema (`ErrorKind`) y solo `GlobalExceptionHandler` lo convierte a HTTP, con las mismas respuestas. Una regla ArchUnit impide que vuelvan a depender de Spring.
- [x] **TASK-1137 [FINANCE/CASH-CONTROL] [FULLSTACK] (`PB-122`, `ADR-0045`):** Estados del turno, cierre ciego en dos pasos, devolución al cajero, propiedad de la caja e historial (`V64`). Corrige el error al abrir caja después de pasar una sucursal de cajas individuales a compartida. Quedan para después las devoluciones (§3.3) y los permisos nuevos de la [especificación](./project/sprints/sprint_11_shift_and_counter_reconciliation_design.md).
- [x] **TASK-1136 [FINANCE] [BACKEND] (`PB-122`):** Turno, jornada y autorizaciones migrados a hexagonal (`domain`, `application`, `infrastructure`) sin cambiar rutas, permisos ni comportamiento. `CashShiftService` se reparte por caso de uso. Gastos conserva su estructura. Primer paso de la etapa 2 de la [especificación](./project/sprints/sprint_11_shift_and_counter_reconciliation_design.md).
- [x] **TASK-1135 [UI KIT/FINANCE] [FRONTEND] (`PB-122`):** Tablas en filas apiladas para móvil (`appStackedRows`), paginación compacta y regla de adopción gradual ([Design System §9](./sdd/05_design_system.md)). Aplicada en Ventas y Pedidos, Gastos, Mis Turnos y detalle de venta. Corrige además el menú contextual del Topbar, que ensanchaba la pantalla en móvil en todos los módulos.
- [x] **TASK-1134 [INVENTORY/FINANCE/AUTH] [ARQ/SDD] (`PB-122`):** Especificación del rediseño de turnos, mostrador, almacenes, autorizaciones y "Supervisión de Ventas" ([especificación](./project/sprints/sprint_11_shift_and_counter_reconciliation_design.md)). Confirmada el 31/12/2026 con [`ADR-0045`](./adr/0045_shift_counter_reconciliation_and_warehouses.md). Los prototipos y la construcción siguen en `TASK-1128`.
  - [x] **Parte Grupo 1 (caja y autorizaciones):** motor de handlers, `AuthorizationApprovedEvent`, `payload_json`, autorización con PIN de cualquier tipo y bloqueos de cierre.
  - [x] **Etapa 3, Supervisión de Ventas:** reemplaza a *Finanzas y Arqueos* (`V68`) con **Jornadas · Turnos · Autorizaciones** y una revisión única del turno, también en *Mis Turnos*; consolidar cuadrados; la jornada la abre y cierra quien supervisa. E2E afectadas en verde (`21/21`).
    - Caso sin definir: cerrar la jornada con turnos en revisión **con diferencia** (§11 de la especificación). Quedan *En revisión*. Decidido (31/12/2026): se deja así.
    - Pendiente de etapas anteriores: en Caja no está *Autorizar todas* con un solo PIN (§5).
  - [x] **Etapa 4, almacenes (backend, `V69`):** Mostrador y Almacén por sucursal, stock, lotes y Kardex por lugar, traslados idempotentes, permisos `inventory:transfer` e `inventory:warehouses_manage` y programa `INVENTORY_WAREHOUSES`. Las ventas y la disponibilidad usan solo el mostrador. Migración comprobada en PostgreSQL 19 sin cambios de cantidades.
    - Caso sin definir: a dónde entra la mercadería que llega sin indicar lugar (compras, carga inicial, importación y sobrantes). De momento al mostrador, como hasta ahora. Decidido (31/12/2026): elegir el lugar al recibir (`TASK-1149`).
    - `local_data/test-data/` (fuera de Git) todavía inserta stock sin almacén y hay que ajustarlo.
  - [x] **Etapa 4, política al agotarse (backend, `V70`):** `inventory.stockout_policy` (Bloquear, Avisar y permitir, No controlar) por Empresa y Sucursal, con el ajuste del producto por encima, reemplaza a `inventory.deduction_mode` e `inventory.allow_negative_stock`. Equivalencia P6 comprobada en PostgreSQL. En el producto, «No controlar» es la estrategia sin inventario que ya existía.
    - Caso sin definir: con «Avisar y permitir», una venta que solo se cubre con stock vencido sigue bloqueada mientras la política de vencidos sea bloquear, como hasta ahora con el modo permisivo. Quien usaba «permitir stock negativo» antes podía venderla. Decide el usuario. Decidido (31/12/2026): se deja así.
  - [x] **Etapa 4, pantallas:** *Inventario → Almacenes y Mostradores* (stock por lugar con lotes, traslados, alta y desactivación según permiso), almacén en el Kardex y ajuste *Al agotarse* en el producto (`PUT /api/v1/catalog/dishes/{id}/stockout-override`). Revisada en escritorio y móvil.
  - [x] **Etapa 5, verificación y conteo del mostrador (`V71`):** verificación al abrir (chip *Mostrador* en Caja), conteo ciego en el cierre (*Paso 2 de 3*), cuadre en la revisión con devolución propia, columna en Turnos, ajuste del inventario por diferencia al consolidar y permiso `inventory:counter_count`. Probado en escritorio y móvil contra PostgreSQL 19.
    - Casos sin definir (§11 de la especificación): qué productos se cuentan, cierre sin verificar, roles propios sin el permiso y ventas sin conexión de turnos anteriores. Decidido (31/12/2026): se cuenta todo lo del mostrador por ahora (`TASK-1150`) y el permiso se asigna a mano en Roles; los dos casos de criticidad baja siguen abiertos.
  - [x] **Etapa 5, extracción de almacén (`V72`):** *Nueva solicitud* en Caja (reemplaza a *Gastos*), extracción con autorización que mueve el stock al aprobarse, lista en el cuadre del cajero y del supervisor, y permiso `inventory:extraction_request`. Probada contra PostgreSQL 19.
    - Las E2E que usan la sección Gastos se ajustan en la etapa 6.
  - [x] **Etapa 5, reposición al abrir la jornada (`V73`):** parámetros *Stock Inicial del Mostrador* (A, B, C) y límite para resumir (20), configuración diaria por mostrador en Inventario, paso en *Abrir jornada* con *Confirmar*, *Ajustar en Inventario* y *Continuar sin reponer*, traslados automáticos y registro de quién repuso. Probada contra PostgreSQL 19.
  - [x] **Etapa 5, mostradores propios (`V74`):** en modalidad individual, cada turno elige un mostrador libre al abrir (preseleccionado el último), y ventas, anulaciones, disponibilidad, conteo y extracciones usan ese mostrador. Con un solo mostrador nada cambia (caso pendiente de decisión en la especificación, §11). Probada contra PostgreSQL 19. Sin uno libre no se abre, aunque haya un solo mostrador (decidido el 01/01/2027); solo donde hay cuadre de mostrador.
  - [x] **Etapa 5, descuentos fallidos en la revisión:** la revisión del turno avisa qué ventas no descontaron stock y si se siguen reintentando o requieren atención.
  - [x] **Etapa 6, cierre:** E2E al día (`47/47` sobre base limpia), manuales del restaurante, Wiki, diagrama del ciclo de turno y nombres *Supervisión de Ventas* en pantallas.
    - Casos sin definir (§11 de la especificación): cuándo se ofrece el paso y de qué almacén se toma.
  - [x] **Parte Grupo 2 (almacenes):** cubierta por las etapas 4 y 5; el parámetro `inventory.require_counter_count_on_shift_close` no se creó porque el cuadre es parte del cierre cuando aplica.
  - [x] **PIN en Caja (§5):** *Autorizar todas* con un solo PIN y teclado que cambia el orden de los números en cada apertura.
  - [x] **Tope del cupo (§4.2), venta directa:** lo disponible no supera lo que hay en el mostrador de quien vende; las ventas sin conexión se registran igual.
    - Casos (§11 de la especificación): ingredientes de receta en el mostrador (alta; de momento se quedan allí, opciones A y B en `TASK-1153`) y dos aperturas simultáneas sobre el mismo mostrador (baja; `TASK-1152`).
  - [x] **Parte devoluciones:** toda devolución se registra en un turno abierto (`V66`, `refund_records`); en digital, quien autoriza elige de dónde sale el dinero; las anulaciones las decide quien supervisa turnos; drawer "Anular venta" y tabla de devoluciones del turno. Los permisos de almacenes y de Supervisión de Ventas (§7) quedan para las etapas 3 a 5. E2E ejecutadas el 31/12/2026 (`47/47`).
    - Caso sin definir, sin cambios: una devolución en efectivo puede superar el efectivo que hay en la caja, igual que antes.

---

## ✅ Completado en Sprint 11 (`v1.1.0`–`v1.1.1`)

- [x] **TASK-1103 / TASK-1104 / TASK-1111 / TASK-1112 / TASK-1115 (`PB-117`):** Rediseño completo de `/help/wiki` (6 pantallas Stitch, `06_wiki_end_user_standard.md`), Checklist de Primer Día, 9 capturas WebP, diagramas SVG editoriales a color sin tecnicismos y 4 sub-guías de Inventario.
- [x] **TASK-1105 (`PB-118`):** Logo #3 optimizado, favicons, iconos PWA y script reutilizable `scripts/generate-brand-assets.mjs` en ERP y Backoffice.
- [x] **TASK-1110:** Set modular de datos de prueba locales fuera de Git en `local_data/test-data/` certificado sobre PostgreSQL 19.
- [x] **TASK-1116 / TASK-1117 / BUG-1102 / BUG-1103:** Sincronización bidireccional Inventario ↔ Catálogo + Alta Masiva con publicación POS, separación de proyecciones públicas RBAC, fix `fixed` en `<app-column-picker>` y limpieza botón redundante en `/apps`.
- [x] **TASK-1121 / TASK-1122:** Skills `deploy-staging` / `deploy-production`, fix `ParameterCacheService` y liberación **`v1.1.1`** en Producción (`tecton.work`).
- [x] **TASK-1130 [DEVEX/AGENTS] (2026-12-31):** Integración de Claude Code con SSOT `.agents/`: `CLAUDE.md` (imports de `AGENTS.md` y reglas), symlink `.claude/skills`, 4 subagentes wrapper en `.claude/agents/` y permisos de proyecto en `.claude/settings.json` (`git push` y lectura de secretos denegados).
- [x] **TASK-1132 [DESIGN-SYSTEM/STITCH/DOCS] (2026-12-31):** Reglas de diseño en `.agents/rules/design-governance.md` (Design System v3 en toda la UI, Stitch por defecto en `PowerFit Gym POS & Attendance`, chips en el Topbar, drawer relativo y lista de revisión de prototipos) y `05_design_system.md` puesto al día con los 8 temas, el UI Kit completo y los dos niveles de drawer.
- [x] **TASK-1133 [ARQ/HEXAGONAL/DOCS] (2026-12-31):** Arquitectura hexagonal estricta como regla general (`architectural-governance.md` §12): transición gradual desde el enfoque híbrido inicial; obligatoria en código nuevo y, en el existente, al trabajar cada módulo y previa consulta con el ingeniero. `TASK-1129` conserva la auditoría general.
- [x] **TASK-1144 [DEVSECOPS/INFRA] (`P1`, *hallado en la auditoría de `TASK-1123`*):** Actualizar y fijar las imágenes de infraestructura, que el CI no escanea. Caddy `2.9-alpine` → `2.11.9-alpine` (de 7 críticas y 89 altas a 0 y 21), Dozzle `v8.12.7` → `v11.6.7` (de 2 y 57 a 0 y 0) y PostgreSQL `19-alpine` → `19.0-alpine3.25` (1 y 32, sin imagen mejor). **✅ Cerrado en el repositorio (31/12/2026).** Pasos para las VM en [`RUNBOOK_OCI_PROD.md`](../infra/oci/RUNBOOK_OCI_PROD.md).
  - Falta aplicarlo en las VM: seguimiento en `P0-1`.
  - [x] Hallado al probar y ya presente con Caddy 2.9 (baja): los bloqueos de rutas sensibles y de subidas de `http_hardening` no se aplicaban en los sitios con `handle`. **✅ Resuelto por `TASK-1145`.**
  - `docker/.env.cloud.example` aún cita `caddy:2.9-alpine` en un comentario (los agentes no pueden leerlo ni editarlo).

---

## 🔮 Pasado al Product Backlog (corte del 02/01/2027)

Todo lo que no es P0 salió de este tablero, con su texto y sus opciones:

- **Primeras semanas (P1):** [`PB-123`](./project/product_backlog/01_prioridad_p1_alta.md#pb-123).
- **Mejoras y casos poco frecuentes (P2):** [`PB-124`](./project/product_backlog/02_prioridad_p2_media.md#pb-124).
- **Producto futuro y deuda técnica (P3):** [`PB-125`](./project/product_backlog/03_prioridad_p3_baja_futuro.md#pb-125).
