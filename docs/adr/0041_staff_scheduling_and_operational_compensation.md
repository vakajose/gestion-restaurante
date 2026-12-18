---
title: "ADR-0041: Personal Multi-Vertical, Horarios y Turnos, y Compensación Operativa Desacoplada"
category: "adr"
tags:
  - adr
  - staff
  - scheduling
  - compensation
  - gym
  - spring-modulith
  - soft-delete
  - app-launcher
last_updated: "2026-12-17"
status: "accepted"
---

# ADR-0041: Personal Multi-Vertical, Horarios y Turnos, y Compensación Operativa Desacoplada

> **Hitos de Backlog:** [`PB-109`](../project/product_backlog/01_prioridad_p1_alta.md#pb-109) (evoluciona [`PB-104`](../project/product_backlog/01_prioridad_p1_alta.md#pb-104)), [`PB-110`](../project/product_backlog/01_prioridad_p1_alta.md#pb-110), [`PB-111`](../project/product_backlog/03_prioridad_p3_baja_futuro.md#pb-111)  
> **Iniciativas:** `INI-01` (Plataforma Multi-Rubro y Gimnasio v2), `INI-03` (Modularidad Spring Modulith y Gobernanza de Ciclo de Vida `ADR-0039`)

---

## 1. Contexto

El módulo inicial `modules.coaches` (`V43`, `TASK-1007`) mezclaba en un único agregado de gimnasio la ficha del entrenador, un modo informativo de horario y un registro manual de comisiones (`coach_commission_entries`) sin conexión real con horarios ni asistencias. Durante las sesiones de co-diseño con el negocio cliente y el estudio de patrones ERP/verticales (Odoo *Employees + Planning + Attendances*, Mindbody, ABC Glofox, Wodify), surgieron requisitos estructurales claros:

1. **Separación entre Usuarios del ERP y Personal Operativo:** Un negocio emplea colaboradores que no necesariamente tienen cuenta de acceso al sistema (limpieza, instructores externos, personal de apoyo), así como recepcionistas, cajeros y coaches vinculados opcionalmente a un usuario.
2. **Planificación operativa agnóstica con soporte de solapamientos:** Necesidad de modelar **Disciplinas y Áreas** (unificando clases dirigidas con inicio/fin como *CrossFit* o *Spinning* y áreas continuas como *Musculación Abierta*), **Salones/Espacios** opcionales, **Plantillas semanales recurrentes** y un **Calendario operativo** con manejo ágil de suplencias, ausencias, cancelaciones y turnos extraordinarios.
3. **Evaluación transparente sin restringir al cliente final:** En gimnasios con acceso libre, los socios no están asignados estrictamente a un turno ni a un coach. La administración evalúa el desempeño y pago de cada coach cruzando los **turnos/franjas cubiertas por el coach** contra las **asistencias reales de socios** registradas en Recepción/Kiosco dentro de esas franjas, evitando además que un doble escaneo cercano infle artificialmente el conteo.
4. **Cero acoplamiento con Finanzas ni nómina legal contable:** La evaluación y los borradores de liquidación operativa deben mantenerse independientes de `modules.finance` (arqueos/caja POS) y de una futura planilla contable/tributaria. Asimismo, la gestión general de **Proveedores y Compras** queda fuera hacia un módulo propio (`PB-111`).

---

## 2. Decisión Arquitectónica

Se reemplaza limpiamente `modules.coaches` (`COACHES_MANAGEMENT` / `/coaches`) por un diseño en **3 módulos backend Spring Modulith en DAG acíclico** y **2 aplicaciones cohesionadas en el App Launcher** bajo una nueva sección **`EQUIPO Y HORARIOS`**.

### 2.1 Topología Modular Spring Modulith (DAG Acíclico)

```text
modules.staff  (Directorio multi-vertical de colaboradores, SPI StaffArchiveGuard, Papelera STAFF)
     ▲
     │ .api
modules.scheduling  (Disciplinas, Salones, Plantillas semanales, Proyección híbrida + Excepciones, Papelera SCHEDULING)
     ▲                                        ▲
     │ .api                                   │ .api (gancho Etapa 2: Planes ↔ Turnos)
modules.compensation ◄────────────────── modules.subscriptions
(Cruce Turnos × Asistencias, Deduplicación,  (Asistencias concedidas vía SubscriptionPublicApi)
 Políticas y Cortes DRAFT→APPROVED→PAID/VOIDED)
```

* **`modules.staff`:** 100% agnóstico de vertical. No conoce horarios, gimnasio ni montos. Expone `StaffPublicApi` y el SPI `StaffArchiveGuard` para que módulos dependientes (`scheduling`, `compensation`) evalúen bloqueos antes de archivar/inactivar colaboradores.
* **`modules.scheduling`:** Agnóstico de vertical. Solo consume `StaffPublicApi` y `BranchPublicApi`. No conoce pagos ni suscripciones.
* **`modules.compensation`:** Orquestador que lee `StaffPublicApi`, `SchedulingPublicApi`, `SubscriptionPublicApi`, `BranchPublicApi` y `ConfigurationPublicApi`. Desacoplado de `modules.finance`.
* **`modules.analytics`:** Puente en `/api/v1/reports/coaches` actualizado para consultar `CompensationPublicApi` manteniendo compatibilidad hasta el rediseño futuro de reportería (`PB-103`).

### 2.2 Modelo Híbrido de Calendario (`shift_templates` + `shift_occurrences`)
* Las **`shift_templates`** proyectan dinámicamente bloques en memoria (`ScheduleCalendarProjector`) según `days_of_week_mask` (Lun–Dom) y rango `[effective_from, effective_until]`.
* Solo se persisten filas en **`shift_occurrences`** cuando existe un ajuste puntual: **suplencia** (`SUBSTITUTED`), **ausencia** (`ABSENT`), **cancelación** (`CANCELLED`), **confirmación/ajuste de horario** (`COVERED`) o **turno extraordinario sin plantilla** (`template_id IS NULL`).
* Bajo el modo por defecto `staff.attendance_enforcement_mode = OPEN_BY_SCHEDULE`, todo turno proyectado vigente sin ausencia ni cancelación se considera cubierto por su titular/suplente.

### 2.3 Separación de Ventana Anti-Rebote de Puerta vs. Ventana de Cómputo de Asistencias
* **`gym.access_antipassback_minutes`** (default `5` min, `ADR-0038`) continúa regulando el **bloqueo operativo en Recepción/Kiosco**.
* Se introduce **`scheduling.attendance_dedup_minutes`** (`INTEGER`, default `60` min, ámbito `BRANCH`): ventana mínima entre dos ingresos concedidos consecutivos de un mismo socio para ser computados como **asistencias válidas distintas** al evaluar turnos y coaches (`AttendanceDeduplicator`).
* **Auditoría intacta:** Todas las marcaciones crudas permanecen almacenadas y visibles en `attendance_logs`; la deduplicación aplica exclusivamente en evaluación/reportería operativa.

### 2.4 Atribución de Asistencias y Solapamientos
* Cada asistencia válida (`GRANTED` / `GRANTED_GRACE`) convertida a la zona horaria de la sucursal (`branches.timezone`, `ADR-0006`) se evalúa contra los turnos cubiertos del día en su rango `[start_time, end_time)`:
  * **1 turno activo en la franja:** atribución directa a ese turno/colaborador.
  * **Más de 1 turno activo solapado en la franja:** si existe una disciplina marcada como **abierta por defecto** (`is_default_open = TRUE`, máx. 1 por sucursal/alcance), el ingreso general de plan libre se atribuye a dicha disciplina/área y todos los turnos solapados reciben la bandera **`overlapWarning = true`** para informar con transparencia al administrador sin inventar asignaciones artificiales.

### 2.5 Políticas de Compensación (Evidencia Primero, Cálculo Opcional Después)
* Toda evaluación muestra primero los hechos operativos (**turnos cubiertos, horas trabajadas, asistencias válidas, socios únicos, detalle turno por turno y avisos de solapamiento**).
* Sobre esa base puede configurarse opcionalmente `staff_compensation_policies` con modalidades Etapa 1: `MANUAL_ONLY`, `FIXED_PERIOD` (`DAILY`/`WEEKLY`/`BIWEEKLY`/`MONTHLY`), `HOURLY`, `FIXED_PER_SHIFT` y `PER_ATTENDEE`.
* Los cortes (`staff_settlement_batches`) nacen en `DRAFT` con `calculated_amount`, `manual_adjustment` editable y `final_amount`, avanzando por `APPROVED → PAID` o `VOIDED` bajo permiso separado `compensation:approve`.

### 2.6 Navegación, Papelera (`ADR-0039`), UX y Puntos de Extensión Etapa 2
* **App Launcher (`ADR-0040`):** Nueva sección **`EQUIPO Y HORARIOS`** con **`Personal`** (`/staff`: *Colaboradores | Coberturas y Excepciones | Evaluación y Pagos*) y **`Horarios y Turnos`** (`/scheduling`: *Calendario Semanal/Cronológico | Plantillas de Turnos | Disciplinas y Salones*). Redirección limpia `/coaches` → `/staff`.
* **Empresa (`/company`):** La pestaña de cuentas de acceso al ERP pasa de `"Personal"` a **`"Usuarios"`** para evitar ambigüedad semántica.
* **Papelera Centralizada (`ADR-0039`):** Módulos `STAFF` (*Personal*) y `SCHEDULING` (*Horarios y Turnos*) con bloqueo `409 Conflict` al restaurar si colisiona `document_number` o `user_id`.
* **Reglas UI:** Formularios y ediciones rápidas en **`<app-drawer>`**; modales reservados exclusivamente para decisiones críticas (`<app-lifecycle-impact-modal>` y confirmación de pago/anulación de corte); **100% de textos en español**.
* **Puntos de extensión reservados para Etapa 2 (en `PB-109` / `PB-110`):**
  1. Parámetro `staff.attendance_enforcement_mode = STRICT_CHECKIN` y futura tabla `staff_attendance_logs` reutilizando Recepción/Kiosco.
  2. Modalidades avanzadas de compensación (`TIERED_ATTENDANCE`, `BASE_PLUS_THRESHOLD`).
  3. Vínculo formal **Planes/Suscripciones ↔ Disciplinas/Turnos** en modos `OPEN`, `REFERENTIAL` y `STRICT`.
  *(Nota: Las especificaciones detalladas de Etapa 2 se afinarán tras feedback real de Etapa 1; se emitirá un ADR adicional solo si Etapa 2 introduce cambios estructurales mayores fuera de estos puntos).*

---

## 3. Consecuencias

* **Positivas:** Arquitectura limpia reutilizable en Restaurante/Retail sin reescrituras; transparencia total para el negocio cliente en liquidaciones; cero contaminación de `modules.finance`; migración `V55` no destructiva de datos existentes en `coaches` y `coach_commission_entries`.
* **Deuda consciente / Trade-offs:** La atribución de planes libres en franjas con múltiples áreas solapadas depende de marcar una disciplina abierta por defecto y de la revisión administrativa de alertas de solapamiento hasta implementar reserva/marcación por clase en Etapa 2.
