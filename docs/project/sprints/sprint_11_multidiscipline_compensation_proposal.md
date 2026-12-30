# Especificación Arquitectónica v3: Planes Multi-Disciplina, Multi-Ingreso y Compensación Pluggable (`TASK-1124` / `PB-120`)

> **Estado:** `ESPECIFICACIÓN DEFINIDA POST-REUNIÓN CLIENTE — LISTA PARA CONGELAR E IMPLEMENTAR (TASK-1125)`  
> **Módulos involucrados (`ADR-0041`):** `modules.subscriptions`, `modules.scheduling`, `modules.compensation`, `modules.configuration`  
> **Alcance Ingeniería vs. Configuración Día 1 Cliente:**
> - **Ingeniería implementa:** Capa 0 completa (`Plan ↔ Disciplinas` + horarios en contrato `customer_subscription_schedules`), **3 estrategias componibles en cadena** (`OPERATOR_OVERRIDE`, `PREFERRED_SCHEDULE_MATCH`, `PRIORITY_CASCADE` con ventana configurable `[-pre, +post]` y sub-ordenamiento desacoplado), deduplicación por `(socio, disciplina)`, **`DISCIPLINE_SPLIT` (`0%–100%` + alerta pre-vuelo)** y **`multiAccessCapMode` (`DAILY_BUDGET_SPLIT` y `UNCAPPED`)**. *(Se difiere `PERIOD_CAP` / expansión completa de `ASSIGNED_CAPACITY` a un sprint futuro).*
> - **Configuración Día 1 para el cliente actual:** Cadena `["PRIORITY_CASCADE"]` (asumiendo el riesgo operativo acordado) + `EFFECTIVE_ATTENDANCES` + `DISCIPLINE_SPLIT` `100% CrossFit / 0% Musculación` (preparado para cambiar a `X% / Y%` cuando Musculación tenga coach).

---

## 1. Modelo de Datos — Capa 0 (Desacoplando Plan Comercial vs. Horario Contratado)

### Decisión de Dominio (Horarios en el Contrato, NO en el Plan ni en el Socio)
- **`membership_plans` (Plantilla comercial):** Define *qué vende el negocio* (duración o paquete de sesiones, tope diario global opcional, y **qué disciplinas incluye**). Un plan **no acopla el horario personal del socio**. *(Los campos legacy `allowed_time_from`/`allowed_time_to` permanecen solo como restricción comercial opcional avanzada para planes tipo "Happy Hour / Mañana", nunca como horario asignado del alumno).*
- **`membership_plan_disciplines` (Relación estructural `1:N`):** Declara las disciplinas habilitadas por el plan, su cupo diario individual, su prioridad estructural (`1, 2, 3...`), su peso económico (`0%–100%`) y su política de cumplimiento (`OPEN` | `REFERENTIAL` | `STRICT` futuro `PB-121`).
- **`customer_subscription_schedules` (Horario del Plan Contratado — Modificable en cualquier momento):** Vincula **`customer_subscription_id` + `discipline_id`** con el turno/franja elegida para ese contrato específico (`shift_template_id` o franja horaria/salón). Al vivir sobre la suscripción contratada:
  - Si un socio cambia de turno de `07:00` a `19:00` a mitad de mes, se edita directamente en su contrato vigente sin tocar la plantilla del plan ni a otros socios.
  - Si un mismo socio tiene 2 planes distintos, cada contrato mantiene su propia configuración.
  - Alimenta hoy a `PREFERRED_SCHEDULE_MATCH` (`REFERENTIAL`) y alimentará mañana a `CheckInPolicyEngine` (`STRICT`, `PB-121`).

```mermaid
erDiagram
    membership_plans ||--o{ membership_plan_disciplines : "habilita disciplinas"
    membership_plans ||--o{ customer_subscriptions : "instancia contratos"
    customer_subscriptions ||--o{ customer_subscription_schedules : "declara horarios por disciplina"
    customer_subscriptions ||--o{ attendance_logs : "registra ingresos"

    membership_plan_disciplines {
        uuid id PK
        uuid tenant_id
        uuid plan_id FK
        uuid discipline_id "Ref lógica modules.scheduling"
        uuid space_id "Nullable: salón específico"
        varchar schedule_enforcement_mode "OPEN | REFERENTIAL | STRICT"
        int daily_limit "Nullable: ej. 1 para CF, NULL libre"
        int attribution_priority "1 = mayor prioridad estructural"
        numeric revenue_weight_pct "0.00 a 100.00 (suma 100%)"
        numeric fixed_allocation_amount "Nullable: alternativa a %"
    }

    customer_subscription_schedules {
        uuid id PK
        uuid tenant_id
        uuid subscription_id FK
        uuid discipline_id
        uuid shift_template_id "Nullable: turno plantilla preferido"
        time preferred_start_time "Nullable: franja personalizada"
        time preferred_end_time "Nullable"
        int days_of_week_mask "Nullable: Lun-Dom"
        uuid space_id "Nullable: salón preferido/asignado"
        boolean is_active
        timestamptz updated_at
        uuid updated_by
    }

    attendance_logs {
        uuid id PK
        uuid subscription_id FK
        timestamptz checked_in_at
        uuid attributed_discipline_id "Nullable: set solo en OPERATOR_OVERRIDE"
        uuid secondary_discipline_id "Nullable: para marcar Ambos"
        varchar attribution_source "Nullable: OPERATOR_OVERRIDE"
        uuid attributed_by "Nullable: operador/admin que sobrescribió"
        timestamptz attributed_at "Nullable"
    }
```

> **Integridad Spring Modulith (Cero Ciclos):** `modules.subscriptions` guarda UUIDs de `discipline_id` / `space_id` / `shift_template_id` validando existencia vía `SchedulingPublicApi` (dirección ya permitida en `ADR-0041` §2.1). `modules.scheduling` jamás depende de `subscriptions`.

---

## 2. Patrón de Diseño — Strategy + Chain of Responsibility Configurable + Estado de Atribución

### 2.1 ¿Por qué **Strategy + Chain of Responsibility** (y dónde vive el **Estado**)?
1. **Strategy (`AttendanceAttributionStrategy`):** Encapsula cada algoritmo como unidad independiente y testeable por TDD puro (`< 10 ms`), sin `if/else` gigantes. Cada estrategia devuelve un tipo sellado:
   ```java
   sealed interface AttributionOutcome {
       record Resolved(
           UUID disciplineId,
           UUID secondaryDisciplineId,
           AttributionSource source,
           String reason
       ) implements AttributionOutcome {}

       record Unresolved(String reason) implements AttributionOutcome {}
   }
   ```
2. **Chain of Responsibility Configurable (`AttributionPipeline`):** Lee la lista ordenada `attributionChain` desde la configuración de la política de compensación (`CompensationPolicyConfigDto`) y ejecuta cada estrategia en el orden configurado **hasta que una devuelva `Resolved`**. Si ninguna resuelve, la asistencia termina en estado `UNRESOLVED` (visible en UI para auditoría, sin inventar pagos).
   - **Permite TODAS las combinaciones que solicitaste sin cambiar código:**
     - `["OPERATOR_OVERRIDE", "PREFERRED_SCHEDULE_MATCH", "PRIORITY_CASCADE"]` *(Default recomendado)*: si el operador sobrescribió gana él; si no, intenta horario referencial del contrato; si no tiene o no coincide, degrada a cascada por prioridad.
     - `["PRIORITY_CASCADE"]` *(Configuración Día 1 de este cliente)*: solo cascada pura.
     - `["OPERATOR_OVERRIDE", "PRIORITY_CASCADE"]`: cascada con válvula de escape manual del operador.
     - `["PREFERRED_SCHEDULE_MATCH"]`: exclusivamente horario referencial (sin fallback; el resto queda `UNRESOLVED`).
     - `["OPERATOR_OVERRIDE"]`: exclusivamente lo etiquetado manualmente por el operador.
     - `["PRIORITY_CASCADE", "PREFERRED_SCHEDULE_MATCH"]`: orden invertido si algún negocio lo prefiere.
3. **Estado de Atribución (`AttributionResolutionState`):** Modela el ciclo de vida del resultado de atribución sobre cada asistencia (evaluado al vuelo hasta que el corte se sella en `PAID`):

```mermaid
stateDiagram-v2
    [*] --> AUTO_SINGLE_PLAN : Plan con 1 sola disciplina (Capa 0)
    [*] --> PIPELINE_EVAL : Plan con >=2 disciplinas

    PIPELINE_EVAL --> OPERATOR_OVERRIDDEN : Paso OPERATOR_OVERRIDE activo y registro etiquetado
    PIPELINE_EVAL --> AUTO_RESOLVED : Paso PREFERRED_SCHEDULE o PRIORITY_CASCADE resuelve
    PIPELINE_EVAL --> UNRESOLVED : Ningún paso de la cadena resolvió

    AUTO_RESOLVED --> OPERATOR_OVERRIDDEN : Operador autorizado corrige disciplina
    UNRESOLVED --> OPERATOR_OVERRIDDEN : Operador autorizado asigna disciplina
    OPERATOR_OVERRIDDEN --> PIPELINE_EVAL : Operador limpia override (revierte a automático)

    AUTO_SINGLE_PLAN --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
    AUTO_RESOLVED --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
    OPERATOR_OVERRIDDEN --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
    UNRESOLVED --> FROZEN_IN_SETTLEMENT : Corte liquidado (PAID)
```

### 2.2 Desacoplamiento de `PRIORITY_CASCADE` y Ventana Configurable `[-pre, +post]`
- **Separación Datos vs. Algoritmo:**
  - Los **datos estructurales** (`attribution_priority`, `daily_limit`) viven en **Capa 0 (`membership_plan_disciplines`)**.
  - Las **reglas de ejecución** viven en la política de compensación (`CompensationPolicyConfigDto`), de modo que `PriorityCascadeStrategy` consulta los datos del plan pero decide según su sub-configuración:
    - `priorityCascadeOrdering`:
      - **`PLAN_PRIORITY_FIRST` *(Default)*:** Evalúa las disciplinas candidatas activas en esa hora en orden ascendente de `membership_plan_disciplines.attribution_priority` respetando `daily_limit` del día.
      - **`CHRONOLOGICAL_ORDER`:** Ignora pesos estructurales del plan y prioriza por orden cronológico de llegada contra clases dirigidas activas primero y áreas abiertas después.
    - **Ventana de tolerancia configurable en minutos (`[-pre, +post]`):**
      - **`preClassToleranceMinutes`** (int, default `15`, rango `0–60`): minutos **antes** del inicio del turno (`startTime - pre`) que todavía se atribuyen a esa clase (ej. llegar `06:48` para CrossFit `07:00`).
      - **`postClassToleranceMinutes`** (int nullable, default `15`, rango `0–120`; `null` = toda la duración `[startTime, endTime)`): minutos **después** del inicio (`startTime + post`) dentro de los cuales un ingreso se considera entrada a esa clase dirigida. Si el socio llega a las `07:35` con `post = 15`, **no entra en CrossFit** y cae limpiamente al siguiente candidato de la cascada (*Musculación*)!

### 2.3 Flujo Completo del Pipeline de Evaluación (Secuencia)

```mermaid
sequenceDiagram
    autonumber
    participant CS as CompensationServiceImpl
    participant AP as AttributionPipeline
    participant ST as Strategies (Override / Preferred / Cascade)
    participant DD as AttendanceDeduplicator
    participant VAL as SubscriptionSessionShareStrategy

    CS->>AP: resolveDayAttendances(branchShifts, rawAttendances, planDisciplines, subSchedules, policyConfig)
    loop Por cada socio y día calendario (en branches.timezone)
        alt Plan tiene 1 sola disciplina (Capa 0)
            AP-->>AP: AUTO_SINGLE_PLAN (100% determinístico)
        else Plan tiene >=2 disciplinas (Combinado)
            loop Por cada paso en policyConfig.attributionChain
                AP->>ST: tryResolve(ctx)
                alt Devuelve Resolved(disciplineId)
                    ST-->>AP: Resolved + motivo legible
                    Note right of AP: Detiene la cadena para este check-in
                else Devuelve Unresolved
                    ST-->>AP: Unresolved → continúa al siguiente paso
                end
            end
        end
    end
    AP-->>CS: List<AttributedAttendance>
    CS->>DD: deduplicateByCustomerAndDiscipline(attributed, dedupMinutes)
    Note right of DD: Clave = (customerId, resolvedDisciplineId)<br/>Evita borrar 2ª marca legítima en otra área < 60 min
    DD-->>CS: ValidAttendances por ShiftKey
    CS->>VAL: evaluateShift(ctx + DisciplineSplit + MultiAccessCapMode)
    VAL-->>CS: Monto sugerido + Evidencia (Turno × Plan × Fuente de atribución)
```

---

## 3. Contrato de Configuración en `CompensationPolicyConfigDto` (`config_json`)

Toda la configuración vive de forma cohesiva y tipada dentro de la **Política de Compensación** (`compensation_policies.config_json` cuando `compensation_mode = SUBSCRIPTION_SESSION_SHARE`), editable desde la pestaña **`Políticas de Pago`** en `/staff` con **presets rápidos** (ej. *"Estándar Recomendado"*, *"Solo Cascada Simple"*, *"Manual Operador"*) más panel avanzado colapsable (`<app-step-section>`):

```json
{
  "sessionValuationBasis": "EFFECTIVE_ATTENDANCES",
  "workingDaysDivisor": null,
  "multiAccessCapMode": "DAILY_BUDGET_SPLIT",
  "attributionChain": [
    "OPERATOR_OVERRIDE",
    "PREFERRED_SCHEDULE_MATCH",
    "PRIORITY_CASCADE"
  ],
  "operatorOverrideConfig": {
    "enabled": true,
    "allowCashierRole": false
  },
  "priorityCascadeConfig": {
    "orderingMode": "PLAN_PRIORITY_FIRST",
    "preClassToleranceMinutes": 15,
    "postClassToleranceMinutes": 15
  }
}
```

### Control de Permisos para `OPERATOR_OVERRIDE` (Cajero vs. Administrador)
- **Doble control limpio y seguro:**
  1. **Política (`operatorOverrideConfig.enabled` + `allowCashierRole`):** Permite que el administrador active o desactive si esta política admite overrides y si los cajeros/recepcionistas pueden aplicarlos (o solo administradores/supervisores).
  2. **Permiso RBAC granular (`compensation:override_attendance`):** Asignado por defecto a `ADMIN_TENANT`/`SUPERADMIN` y delegable a `CASHIER` / `RECEPTIONIST` desde `/company?tab=roles`. El botón de reclasificación en `/subscriptions/reception` solo aparece si la política permite override **y** el usuario posee el permiso (o rol supervisor).
  - **Regla inviolable:** **Nunca se muestra selector al socio en el kiosco.**

---

## 4. Capa 2 — Valorización Financiera Acordada

1. **`DISCIPLINE_SPLIT` (`0%–100%` o Monto Fijo) + Trigger de Validación Pre-Vuelo:**
   - Configurable en `membership_plan_disciplines` (incluyendo **`100% CrossFit / 0% Musculación`** para el Día 1 de este cliente, o `70% / 30%` a futuro).
   - Al guardar el plan en `/subscriptions/plans`, el backend consulta `SchedulingPublicApi`:
     - Si una disciplina con `% > 0` **no tiene coaches asignados en ningún turno activo** → **Warning Banner no bloqueante** (*"«Musculación» no tiene colaboradores asignados actualmente; ese % quedará como margen del gimnasio o puedes cambiarlo a 100%/0%"*).
     - Si una disciplina con **`0%`** **sí tiene coaches con política `SUBSCRIPTION_SESSION_SHARE`** → **Warning Banner no bloqueante** (*"«CrossFit» tiene coaches pagados por sesión; con 0% sus asistencias de este plan valdrán Bs. 0.00"*).
   - El cálculo en `SubscriptionSessionShareStrategy` opera sobre el **sub-monto asignado a cada disciplina** (`paidAmount × weightPct / 100`) y divide únicamente entre las asistencias válidas de **esa disciplina** en el período (cero distorsión si el socio marca 1 o 2 veces al día).
2. **`multiAccessCapMode` (Alcance Sprint 11):**
   - **`DAILY_BUDGET_SPLIT` *(Default seguro)*:** En `ASSIGNED_CAPACITY`, un socio aporta como máximo `1 cuota diaria` ($\frac{P}{\text{divisor}}$) por día calendario, dividida entre sus $k$ sesiones válidas de esa disciplina ese día ($\frac{P / \text{divisor}}{k}$).
   - **`UNCAPPED`:** Tarifa fija sin tope diario (el negocio asume explícitamente el costo de entradas extras el mismo día).
   - *(Diferido a sprint futuro: `PERIOD_CAP` y expansión avanzada de `ASSIGNED_CAPACITY`, dado que el cliente actual opera con `EFFECTIVE_ATTENDANCES`).*

---

## 5. Impacto Directo en Horarios y Turnos (`BUG-1109` — Redefinición de `SOLAPAMIENTO`)

En `ScheduleCalendarProjector.java` (L169–191), el badge `SOLAPAMIENTO` dejará de marcar turnos paralelos en áreas distintas y pasará a ser un **control real de conflictos de horario**:
- `hasOverlap = true` **únicamente** cuando dos turnos activos en la misma fecha y sucursal se cruzan en `[startTime, endTime)` **Y** comparten:
  1. **Mismo colaborador (`assignedStaffId != null`)** → `COACH_CONFLICT` (*"Conflicto de coach: el colaborador ya tiene otro turno en este horario"*).
  2. **Mismo salón (`spaceId != null`)** → `SPACE_CONFLICT` (*"Conflicto de salón: el espacio ya está ocupado en este horario"*).
- Dos coaches distintos en dos salones distintos (*CrossFit en Box Principal* + *Musculación en Sala de Pesas*) → **`hasOverlap = false` (calendario limpio)**.
