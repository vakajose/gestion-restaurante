# Especificación Arquitectónica v4: Planes Multi-Disciplina, Multi-Ingreso y Compensación Pluggable (`TASK-1124` / `PB-120`)

> **Estado:** `ESPECIFICACIÓN v4 CONSOLIDADA — LISTA PARA CONGELAR Y CONSTRUIR (TASK-1125)`  
> **Módulos involucrados (`ADR-0041`):** `modules.subscriptions`, `modules.scheduling`, `modules.compensation`, `modules.configuration`  
> **Principio Agnóstico:** Todo el diseño soporta **$1..N$ disciplinas** identificadas exclusivamente por `discipline_id` (UUID). Cualquier mención a *"CrossFit"* o *"Musculación"* en este documento es **únicamente un ejemplo ilustrativo** del primer cliente; cero código ni configuración por defecto asume nombres ni cantidad fija de disciplinas.  
> **Requisito Obligatorio de UX (Google Stitch):** Antes de codificar la interfaz en **`TASK-1125`**, el agente ejecutor **DEBE prototipar y validar las vistas/drawers en Google Stitch** (Políticas de Pago con UX progresiva en 2 niveles, Planes Multi-Disciplina + alerta pre-vuelo, Horarios del Contrato y Reclasificación del Operador).

---

## 1. Modelo de Datos — Capa 0 ($N$ Disciplinas, Horarios en el Contrato y Overrides `1:N`)

### Decisiones de Dominio
1. **Plantilla del Plan (`membership_plans` + `membership_plan_disciplines`):** Define qué comercializa el negocio (duración/sesiones, tope diario global opcional) y las **$1..N$ disciplinas** habilitadas con su cupo diario individual, prioridad estructural (`1..N`), peso económico (`0%–100%`, sumando `100%`; default `100/N`) y modo de cumplimiento (`OPEN` | `REFERENTIAL` | `STRICT` futuro `PB-121`).
2. **Horario en el Plan Contratado (`customer_subscription_schedules`):** El horario/salón de un socio **no vive en el plan ni en el socio**, sino en el **contrato vigente** (`customer_subscription_id` + `discipline_id`), modificable en cualquier momento sin afectar a otros socios.
3. **Bitácora de Puerta Intacta (`attendance_logs`) + Tabla Hija `1:N` (`attendance_discipline_attributions`):**
   - `attendance_logs` permanece **intacta** como registro inmutable de control de acceso *(queda anotada como observación futura revisar si el esquema base de `attendance_logs` requiere evolución en siguientes sprints)*.
   - Los overrides explícitos del operador se guardan en **`attendance_discipline_attributions`** (`1:N` respecto a `attendance_logs`): 0 filas = resolución automática; 1..$K$ filas = el operador atribuyó explícitamente 1 o varias de las $N$ disciplinas habilitadas del contrato del socio.

```mermaid
erDiagram
    membership_plans ||--o{ membership_plan_disciplines : "habilita 1..N disciplinas"
    membership_plans ||--o{ customer_subscriptions : "instancia contratos"
    customer_subscriptions ||--o{ customer_subscription_schedules : "horarios del contrato (modificables)"
    customer_subscriptions ||--o{ attendance_logs : "registra ingresos (inmutable)"
    attendance_logs ||--o{ attendance_discipline_attributions : "0..N overrides del operador"

    membership_plan_disciplines {
        uuid id PK
        uuid tenant_id
        uuid plan_id FK
        uuid discipline_id "Ref lógica modules.scheduling (N disciplinas)"
        uuid space_id "Nullable: salón específico"
        varchar schedule_enforcement_mode "OPEN | REFERENTIAL | STRICT"
        int daily_limit "Nullable: cupo diario para esta disciplina"
        int attribution_priority "1..N: prioridad estructural en el plan"
        numeric revenue_weight_pct "0.00 a 100.00 (suma 100% entre disciplinas del plan)"
        numeric fixed_allocation_amount "Nullable: alternativa a %"
    }

    customer_subscription_schedules {
        uuid id PK
        uuid tenant_id
        uuid subscription_id FK
        uuid discipline_id
        uuid shift_template_id "Nullable: turno plantilla preferido/asignado"
        time preferred_start_time "Nullable: franja personalizada"
        time preferred_end_time "Nullable"
        int days_of_week_mask "Nullable: Lun-Dom"
        uuid space_id "Nullable: salón preferido/asignado"
        boolean is_active
        timestamptz updated_at
        uuid updated_by
    }

    attendance_discipline_attributions {
        uuid id PK
        uuid tenant_id
        uuid attendance_log_id FK "ON DELETE CASCADE"
        uuid discipline_id "Validada contra disciplinas del plan contratado"
        varchar attribution_source "OPERATOR_OVERRIDE"
        uuid attributed_by "Operador o admin que realizó el ajuste"
        timestamptz attributed_at
        varchar notes "Nullable"
    }
```

> **Integridad Spring Modulith (Cero Ciclos):** `modules.subscriptions` referencia `discipline_id` / `space_id` / `shift_template_id` validando existencia vía `SchedulingPublicApi` (dirección permitida en `ADR-0041` §2.1).

---

## 2. Arquitectura Hexagonal Estricta (`modules.compensation`) y Ejecución Síncrona

### 2.1 Estructura Hexagonal Estricta + Regla ArchUnit
`modules.compensation` adopta **Arquitectura Hexagonal estricta** como módulo de referencia para el crecimiento del backend *(se registra tarea en Sprint 12 para auditar y alinear progresivamente los demás módulos)*:

```text
modules/compensation/
├── api/                          # Contratos públicos DTOs y CompensationPublicApi
└── internal/
    ├── domain/                   # Java 25 PURO (0 imports de Spring, JPA ni Jackson)
    │   ├── model/                # AttributionOutcome (List<UUID> disciplineIds), AttributionState, PolicyConfig
    │   ├── strategy/             # AttendanceAttributionStrategy + 3 implementaciones + AttributionPipeline
    │   └── service/              # AttendanceDeduplicator, DisciplineSplitCalculator, MultiAccessCapCalculator
    ├── application/              # Casos de uso (@Service @Transactional) + puertos de salida (Ports)
    └── infrastructure/           # Adaptadores JPA, Repositories, CompensationController, JSONB mappers
```
- **Regla ArchUnit obligatoria en `RestaurantModularityTests`:** `..compensation.internal.domain..` tiene **prohibido** depender de `jakarta.persistence..`, `org.springframework.web..` o `org.springframework.data..`.
- **TDD puro (`< 5 ms`):** Toda la cadena de atribución, tolerancias `[-pre, +post]`, deduplicación por `(socio, disciplina)` y fórmulas de `DISCIPLINE_SPLIT` / `DAILY_BUDGET_SPLIT` se verifican con JUnit 5 sin contexto Spring.

### 2.2 Ejecución Síncrona en Memoria (Decisión de Rendimiento)
- La evaluación continúa siendo **100% síncrona en memoria** sobre **3 consultas SQL en lote (cero N+1)**: `listEffectiveShifts` + `listGrantedAttendances` (con batch de `attendance_discipline_attributions`) + `planDisciplines`/`subscriptionSchedules` indexados en `HashMap`.
- Para un gimnasio grande (`10,000` asistencias/mes), el cálculo en Java 25 toma **`~5–20 ms`** (`< 100 ms` HTTP), garantizando recálculo en vivo inmediato al editar overrides o tolerancias. Al estar aislado en `domain/`, puede envolverse a futuro en Virtual Threads/Jobs sin modificar lógica de dominio.

---

## 3. Patrón de Diseño — Strategy + Chain of Responsibility Configurable + Estado Resiliente

### 3.1 Estrategias Componibles (`List<UUID> disciplineIds`)
```java
public sealed interface AttributionOutcome {
    record Resolved(
        List<UUID> disciplineIds,
        AttributionSource source,
        String humanReason
    ) implements AttributionOutcome {}

    record Unresolved(String humanReason) implements AttributionOutcome {}
}
```
1. **Regla Base Capa 0 (automática):** Si el plan contratado habilita **1 sola disciplina**, resuelve directamente a `[disciplineId]` (`AUTO_SINGLE_PLAN`).
2. **Cadena Configurable (`attributionChain`):** Para planes con $\ge 2$ disciplinas, `AttributionPipeline` ejecuta los pasos habilitados en el orden configurado hasta obtener `Resolved`:
   - **`OPERATOR_OVERRIDE`:** Si está habilitado y existen filas en `attendance_discipline_attributions` para ese ingreso, devuelve sus `disciplineIds` (1..$K$ disciplinas) con precedencia absoluta. *(Nunca pregunta al socio en el kiosco).*
   - **`PREFERRED_SCHEDULE_MATCH`:** Compara el ingreso contra `customer_subscription_schedules` del contrato en ese día/franja (vista completa del día); si coincide, resuelve; si no, devuelve `Unresolved` y pasa al siguiente eslabón.
   - **`PRIORITY_CASCADE`:** Desacoplada de Capa 0; lee `membership_plan_disciplines` y aplica su sub-configuración:
     - `orderingMode`: `PLAN_PRIORITY_FIRST` *(usa `attribution_priority` + `daily_limit` del plan)* o `CHRONOLOGICAL_ORDER`.
     - Ventana de tolerancia configurable **`[-preClassToleranceMinutes, +postClassToleranceMinutes]`** (ej. `-15 min` antes de inicio / `+15 min` después de inicio; si `post` es `null` cubre toda la duración del turno).
**Criterios de `PRIORITY_CASCADE`** (recuperados de la v3; confirmados el 31/12/2026):

- **Candidatas:** las disciplinas del plan con un turno ese día que acepte la hora del ingreso. En una disciplina *De referencia* la ventana es la de tolerancia; en una *Libre*, todo el turno.
- **Según prioridad del plan:** gana la de menor `attribution_priority` que todavía no alcanzó su `daily_limit` del día.
- **Según orden de llegada:** ignora la prioridad y el cupo del plan; cada ingreso, en orden de llegada, va primero a las clases dirigidas activas y después a las áreas abiertas.
- **Horario habitual del contrato:** la franja acepta desde los minutos previos hasta su fin. Se evalúa sobre todo el día antes de repartir cupos con la cascada.
- **Un ingreso se paga a un coach solo si un turno suyo de esa disciplina lo cubre**, también cuando lo asigna el operador.
- **El ajuste manual y el horario habitual gastan cupo:** al asignar un ingreso a una disciplina con cupo, los demás ingresos automáticos del día pueden pasar a la siguiente.
- **Sin el paso *Asignación manual del operador* en la regla**, no se admiten ajustes.

3. **Estado `UNRESOLVED` (solo red de seguridad resiliente):** En operación normal con `PRIORITY_CASCADE` al final de la cadena, prácticamente el 100% resuelve automáticamente; `UNRESOLVED` solo actúa como *fail-safe* sin errores ni pagos inventados cuando el admin elige intencionalmente operar sin respaldo (ej. solo `["OPERATOR_OVERRIDE"]` o ingreso fuera de todo horario).

```mermaid
stateDiagram-v2
    [*] --> AUTO_SINGLE_PLAN : Plan con 1 disciplina (Capa 0)
    [*] --> PIPELINE_EVAL : Plan con 2..N disciplinas

    PIPELINE_EVAL --> OPERATOR_OVERRIDDEN : Paso manual activo con filas 1..N en attendance_discipline_attributions
    PIPELINE_EVAL --> AUTO_RESOLVED : Horario del contrato o Cascada por prioridad resuelve
    PIPELINE_EVAL --> UNRESOLVED : Fail-safe (ningún paso habilitado resolvió)

    AUTO_RESOLVED --> OPERATOR_OVERRIDDEN : Operador autorizado ajusta 1..N disciplinas
    UNRESOLVED --> OPERATOR_OVERRIDDEN : Operador autorizado asigna 1..N disciplinas
    OPERATOR_OVERRIDDEN --> PIPELINE_EVAL : Operador revierte a cálculo automático

    AUTO_SINGLE_PLAN --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
    AUTO_RESOLVED --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
    OPERATOR_OVERRIDDEN --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
    UNRESOLVED --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
```

### 3.2 Coherencia Multi-Coach y Compatibilidad con Políticas Generales vs. por Disciplina
- **Compatibilidad 100% preservada:** La precedencia existente de `CompensationServiceImpl.resolvePolicyForShift` (*política específica por disciplina del coach → política general del coach*) sigue intacta y funcional.
- **Punto de coherencia arquitectónica:** Como la atribución de un ingreso a una disciplina afecta a **todos** los coaches de esa sucursal simultáneamente (un mismo check-in no puede atribuirse a Disciplina A al evaluar al Coach 1 y a Disciplina B al evaluar al Coach 2), la **cadena de atribución (`attributionChain` + tolerancias + permiso de cajero)** debe mantenerse consistente a nivel de **configuración de sucursal/política** (definiendo una única regla activa de atribución por sucursal/política de valor de sesión).
- **Decidido el 31/12/2026:** la regla de atribución es **una sola por sucursal y vive fuera de las políticas de pago**, en la tarjeta *Cómo se cuentan los ingresos* de *Políticas de Pago*. La política conserva solo lo que forma parte de su cálculo (tope diario).
- **Control de permisos de ajuste manual:** Control doble — configuración (`allowCashierRole`) + permiso RBAC `compensation:override_attendance` (Admin por defecto, delegable a Cajero/Recepcionista).

---

## 4. Capa 2 — Valorización Financiera Acordada

1. **`DISCIPLINE_SPLIT` (`0%–100%` para $N$ disciplinas) + Trigger de Validación Pre-Vuelo:**
   - Configurable en `membership_plan_disciplines` (incluyendo `100%` en una disciplina y `0%` en las demás, o reparto libre sumando `100%`).
   - Al guardar el plan en `/subscriptions/plans`, el backend consulta `SchedulingPublicApi`:
     - Si una disciplina con `% > 0` no tiene colaboradores asignados en ningún turno activo → **Warning Banner no bloqueante** sugiriendo confirmar si ese porcentaje queda como margen del negocio o pasarlo a `0%`.
     - Si una disciplina con `0%` sí tiene coaches con pago por valor de sesión → **Warning Banner no bloqueante** avisando que sus asistencias de ese plan valdrán `Bs. 0.00`.
   - En `SubscriptionSessionShareStrategy`, el sub-monto `paidAmount × (weight_k / 100)` se divide únicamente entre las asistencias válidas de esa suscripción para esa disciplina `D_k`.
2. **`multiAccessCapMode` (Alcance Sprint 11):**
   - Solo **`DAILY_BUDGET_SPLIT`** (tope de 1 cuota diaria dividida entre las $k$ entradas válidas del día en esa disciplina) y **`UNCAPPED`** (sin tope).
   - *(Diferido a sprint futuro: `PERIOD_CAP` y expansión completa de `ASSIGNED_CAPACITY`, ya que el cliente actual opera con `EFFECTIVE_ATTENDANCES`).*
**Fórmulas** ([`ADR-0041` §7.2](../../adr/0041_staff_scheduling_and_operational_compensation.md)), con `P` = lo pagado y `P_k = P × peso_k / 100`:

| Caso | Valor de un ingreso a la disciplina `k` |
|---|---|
| Paquete de sesiones | `P_k / sesiones` (el paquete admite varias disciplinas) |
| Duración, asistencias efectivas | `P_k` prorrateado al período / asistencias válidas de la suscripción en `k` |
| Duración, cupo asignado | `P_k / divisor` |

- **`DAILY_BUDGET_SPLIT` solo actúa con cupo asignado:** `(P_k / divisor) / entradas válidas de ese día en k`. Es el valor por defecto. Con asistencias efectivas el reparto ya es exacto y no cambia.
- **Planes sin disciplinas configuradas:** se calculan como hasta ahora.
- **Ingresos pendientes de revisión:** no entran en ningún divisor ni se pagan.

3. **Deduplicación por `(customerId, disciplineId)`:** Evita que dos ingresos legítimos en disciplinas distintas dentro de `scheduling.attendance_dedup_minutes` se descarten entre sí.

---

### 4.1 Casos decididos el 31/12/2026

- **Planes de varias sucursales:** solo admiten disciplinas comunes a todas (sin sucursal propia), porque una disciplina de una sucursal no existe en las demás. Restricción temporal hasta revisar qué conceptos suben a nivel de empresa.
- **Doble marcado en un plan combinado con cupo diario:** el segundo ingreso pasa a la siguiente disciplina. Se acepta; el operador puede corregirlo.

---

## 5. UX Progresiva en 2 Niveles, Google Stitch y Glosario SSOT en Español

### 5.1 Regla Inviolable de Idioma en UI (Cero Enums en Inglés)
El frontend **NUNCA** debe mostrar códigos técnicos internos (`PRIORITY_CASCADE`, `OPERATOR_OVERRIDE`, `PREFERRED_SCHEDULE_MATCH`, `DAILY_BUDGET_SPLIT`, `UNCAPPED`, `PLAN_PRIORITY_FIRST`, `CHRONOLOGICAL_ORDER`, `UNRESOLVED`). Debe usar exclusivamente estas etiquetas legibles:

| Código Interno (Solo Backend / API) | Etiqueta Obligatoria en UI (100% Español) |
| :--- | :--- |
| `OPERATOR_OVERRIDE` | **Asignación manual del operador** |
| `PREFERRED_SCHEDULE_MATCH` | **Horario habitual del contrato** |
| `PRIORITY_CASCADE` | **Prioridad automática de disciplinas** |
| `PLAN_PRIORITY_FIRST` | **Según prioridad definida en el plan** |
| `CHRONOLOGICAL_ORDER` | **Según orden de llegada en el día** |
| `DAILY_BUDGET_SPLIT` | **Repartir cuota diaria entre ingresos del mismo día** |
| `UNCAPPED` | **Sin tope diario (tarifa completa por ingreso)** |
| `AUTO_SINGLE_PLAN` | **Automático (plan de una disciplina)** |
| `AUTO_RESOLVED` | **Automático** *(con tooltip del motivo legible)* |
| `OPERATOR_OVERRIDDEN` | **Ajustado por operador** |
| `UNRESOLVED` | **Pendiente de revisión** |

### 5.2 Diseño UX Progresivo (A Prototipar en **Google Stitch** durante `TASK-1125`)
1. **Nivel 1 — 3 Tarjetas Preset en lenguaje simple (cubre 90% de usuarios):**
   - *Prioridad automática* (`["PRIORITY_CASCADE"]` — configuración Día 1 del primer cliente).
   - *Horario del contrato + respaldo automático* (`["OPERATOR_OVERRIDE", "PREFERRED_SCHEDULE_MATCH", "PRIORITY_CASCADE"]` — recomendado).
   - *Solo asignación manual del operador* (`["OPERATOR_OVERRIDE"]`).
2. **Nivel 2 — Acordeón colapsable `"Ajuste avanzado de reglas"` (`<app-step-section>`, cerrado por defecto):**
   - Lista visual con switches On/Off y botones `↑`/`↓` para activar y ordenar los 3 pasos.
   - Controles contextuales (visibles solo si el paso está activo): permiso para cajeros/recepcionistas, criterio de ordenamiento y 2 inputs de tolerancia (`min antes` / `min después` del inicio de clase) con ejemplo vivo (*"Clase 07:00 → acepta de 06:45 a 07:15"*).
3. **Pantallas a diseñar/validar en Google Stitch en `TASK-1125`:**
   - Drawer **Cómo se cuentan los ingresos** (`/staff`, Políticas de Pago, UX progresiva en 2 niveles).
   - Sección **Disciplinas y Reparto del Plan** en `/subscriptions/plans` (con Warning Banner pre-vuelo).
   - Sección **Horarios del Contrato** al asignar/editar suscripción en `/subscriptions/reception`.
   - Popover/Drawer ligero de **Ajustar disciplinas de ingreso** (`1..N` checkboxes) para operadores autorizados.

---

### 5.3 Prototipos (validados el 31/12/2026)
Proyecto de Stitch `TectonERP` (`1983076949992787988`), con `Tecton Claro — Design System v3`.

| Pantalla | Identificador |
|---|---|
| Regla de ingresos: tarjetas | `fb14ce9b9a3c4750b0b32f05888953ef` |
| Regla de ingresos: ajuste avanzado | `b8c33cacd9cd4eeca37fe7f3d1ffe806` |
| Política de pago (tope diario) | `9bd7cd3c3cce455ca43b44a4a349cf57` |
| Plan: disciplinas y reparto | `1fcbd7163392471a8a6d14a399571487` |
| Recepción: horarios del contrato | `9ed34f905ce9478bbe9b14b8342f3fdd` |
| Recepción: ajustar disciplinas de ingreso | `4d03d68c23234ee5a2ce8d77e107b9d8` |

En la construcción, *Cupo diario* y *Reparto* son campos numéricos, no listas como en el prototipo del plan.

**Decididos el 31/12/2026:** el modo de horario del plan se llama *Libre* o *De referencia*, y el reparto se define solo con porcentajes (sin monto fijo en la interfaz).

---

## 6. Redefinición de `SOLAPAMIENTO` en Horarios (`BUG-1109`)
En `ScheduleCalendarProjector.java`, `hasOverlap = true` se dispara **únicamente** ante conflictos físicos reales en `[startTime, endTime)` dentro de la misma fecha y sucursal:
- **Mismo colaborador (`assignedStaffId != null`)** → `COACH_CONFLICT`: *"Comparte colaborador"*.
- **Mismo salón (`spaceId != null`)** → `SPACE_CONFLICT`: *"Comparte salón"*.
- Turnos simultáneos con distintos coaches y distintos salones → **`hasOverlap = false`**.

Implementado el 31/12/2026. Los motivos van en `overlapReasons`, que puede tener ambos. El aviso de **asistencias compartidas** en Evaluación y Pagos es independiente y sigue igual.
