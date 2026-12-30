# Propuesta de Co-Diseño (v2): Planes Multi-Disciplina, Multi-Ingreso Diario y Atribución de Compensaciones (`TASK-1124`)

> **Estado:** `BORRADOR DE CO-DISEÑO v2 — ACTUALIZADO CON FEEDBACK (Pendiente validación comercial con cliente)`  
> **Prioridad Sprint 11:** `#2 Inmediata` (post-capacitación del primer cliente)  
> **Hitos vinculados:** `PB-120` *(Sprint 11 — evoluciona `PB-109`/`PB-110`)* · `PB-121` *(Sprints futuros — Modo Estricto `STRICT_SCHEDULE_LOCK`)*  
> **Módulos involucrados (`ADR-0041`):** `modules.subscriptions`, `modules.scheduling`, `modules.compensation`  
> **Rama aislada de trabajo:** `docs/sprint11-multidiscipline-compensation`

---

## 1. Diagnóstico Forense del Sistema Actual (5 Hallazgos Críticos)

Al inspeccionar el código vigente de `ADR-0041` (`ShiftAttendanceEvaluator.java`, `SubscriptionSessionShareStrategy.java`, `AttendanceDeduplicator.java`, `SubscriptionPlan.java`), el sistema **solo soporta parcialmente** este escenario y presenta **5 brechas concretas** si el gimnasio activa un área abierta de *Musculación* junto a *CrossFit* (y para escalar a otros gimnasios):

| # | Brecha detectada en código actual | Qué ocurre hoy en producción |
| :-: | :--- | :--- |
| **1** | **Ausencia de vínculo `Plan ↔ Disciplina / Horario / Salón` y modo de cumplimiento** (`SubscriptionPlan.java`, `CustomerSubscription.java`) | Hoy `membership_plans` solo filtra días/horas genéricas (`allowed_days_mask`, `allowed_time_from/to`, `max_checkins_per_day`), pero **no asocia explícitamente disciplinas, horarios/turnos ni salones**, ni distingue si un horario asignado a la suscripción de un socio es **libre (`OPEN`)**, **referencial (`REFERENTIAL`)** o **estricto (`STRICT`)**. |
| **2** | **Secuestro de asistencias por área abierta solapada** (`ShiftAttendanceEvaluator.java` L124–141) | Si *Musculación* se crea como `OPEN_AREA` (`06:00–22:00`), **todas** las clases de *CrossFit* (`07:00–08:00`, `18:00–19:00`) se solapan con *Musculación*. Hoy `resolveOpenDefaultShift()` redirige **el 100% de los ingresos** (¡incluso de socios con plan *Solo CrossFit*!) hacia el área abierta, dejando a los coaches de CrossFit en **0 asistencias**. |
| **3** | **Sobrepago en Planes Full Multi-Ingreso bajo `ASSIGNED_CAPACITY`** (`SubscriptionSessionShareStrategy.java` L99–104) | En **`EFFECTIVE_ATTENDANCES` (Opción B)** el sistema ya está protegido: si un socio paga Bs. 350 y va 3 veces/día (`78` ingresos), el VRS baja automáticamente a `350 / 78 = Bs. 4.49` (nunca paga $> 100\%$). **Pero en `ASSIGNED_CAPACITY` (Opción A, divisor fijo ej. `26`)**, cada entrada vale `350 / 26 = Bs. 13.46`: con 78 ingresos suma **`Bs. 1,050` (300% de lo cobrado al cliente!)**. |
| **4** | **Distorsión económica en Planes Combinados (`CrossFit + Musculación`)** (`SubscriptionSessionShareStrategy.java` L112) | Supongamos: *Solo CrossFit* = `Bs. 250`, *Solo Musculación* = `Bs. 150`, *Combo* = `Bs. 350`. Sin reparto configurable por disciplina:<br>• Si el socio marca **1 vez** (hace CrossFit y pasa a Musculación sin volver a marcar), el coach de CrossFit cobra % sobre **`Bs. 350`** (inflado con el valor de la sala de pesas, salvo que el admin decida explícitamente `100% / 0%`).<br>• Si marca **2 veces** (mañana + noche), `globalValidAttendancesBySubscription` se duplica y la base de CrossFit cae a **`Bs. 175`** (menos que un plan Solo CrossFit de `Bs. 250`!). |
| **5** | **`AttendanceDeduplicator` ignora la disciplina** (`AttendanceDeduplicator.java` L36–47) | La ventana `scheduling.attendance_dedup_minutes` (default `60 min`) agrupa solo por `customerId`. Si un socio marca CrossFit a las `17:58` y vuelve a marcar para Musculación a las `18:55` (57 min después), el segundo ingreso legítimo **se descarta silenciosamente**. |

---

## 2. Arquitectura Propuesta: Separación en 3 Capas Ortogonales

La clave para soportar *CrossFit + Musculación* hoy —y escalar sin reescrituras mañana a 3+ áreas (*Mobility*, *Boxeo*, *Pilates*) o a otros gimnasios con **acceso estricto por horario/salón**— es separar **alcance estructural del plan**, **atribución de disciplina** y **valorización financiera**:

```mermaid
flowchart LR
    A["1. Check-in (Kiosco / Recepción)<br/>Cero preguntas al socio · Valida vigencia/cupo<br/>(y horario/salón en futuro modo STRICT)"]
    B["2. Filtro Estructural Plan ↔ Disciplina/Salón<br/>(Capa 0: 100% Determinístico)"]
    C{"¿Operador fijó override<br/>o Plan mono-disciplina?"}
    D["Atribución Directa /<br/>Precedencia Absoluta del Operador"]
    E["3. AttendanceAttributionStrategy<br/>(Capa 1: Strategy Pattern Pluggable)"]
    F["4. Deduplicación por<br/>(Socio, Disciplina)"]
    G["5. Valorización Financiera<br/>(Capa 2: Discipline Split 0..100% + Multi-Access Cap)"]
    H["Evidencia Transparente<br/>Turno × Plan × Motivo / Estado de Atribución"]

    A --> B --> C
    C -- "Sí (Mono-disciplina u Override Operador)" --> D --> F
    C -- "No (Plan combinado sin override)" --> E --> F
    F --> G --> H
```

### Capa 0 — Prerrequisito Estructural: Vínculo `Plan ↔ Disciplinas / Horarios / Salones`
> *Evoluciona directamente el gancho Etapa 2 previsto en `ADR-0041` §2.6.*

1. **En el Plan (`membership_plan_disciplines`):** Cada plan declara opcionalmente qué **disciplinas** (y opcionalmente qué **salón/espacio** `space_id`) habilita (si no declara ninguna, mantiene comportamiento legacy 100% retrocompatible):

| Campo | Ejemplo: *Solo CrossFit* | Ejemplo: *Solo Musculación* | Ejemplo: *Combo CF + Musc* |
| :--- | :--- | :--- | :--- |
| `discipline_id` | CrossFit | Musculación | `1)` CrossFit · `2)` Musculación |
| `space_id` *(opcional)* | `NULL` (cualquier salón) o *Box Principal* | *Sala de Pesas* | CF: *Box* · Musc: *Sala Pesas* |
| `schedule_enforcement_mode` | `OPEN` / `REFERENTIAL` / `STRICT` *(futuro)* | `OPEN` | CF: `OPEN` o `REFERENTIAL` · Musc: `OPEN` |
| `daily_limit` | `1` (o `NULL` en Full) | `NULL` (ilimitado) | CrossFit: `1` · Musculación: `NULL` |
| `attribution_priority` | `1` | `1` | CrossFit: `1` (estrella) · Musculación: `2` |
| `revenue_weight_pct` *(0–100%)* | `100%` | `100%` | Configurable: ej. `70% / 30%`, `100% / 0%` o monto fijo |

2. **En la Suscripción del Socio (`customer_subscriptions` — opcional):** Cuando una disciplina del plan usa modo `REFERENTIAL` (o en el futuro `STRICT`), la suscripción permite asociar la **franja/plantilla de horario** (`shift_template_id` o rango horario) y/o **salón** preferido/asignado del socio:
   - **`OPEN`:** Acceso libre a cualquier horario de esa disciplina.
   - **`REFERENTIAL`:** El horario/salón elegido **no bloquea la puerta**, pero guía con exactitud la atribución en compensaciones (`PREFERRED_SCHEDULE_MATCH`).
   - **`STRICT` *(Hito futuro `PB-121`)*:** El control de acceso valida y restringe estrictamente que el ingreso corresponda a la disciplina, horario/turno y salón contratados (con opción futura de reserva/aforo).

**Efecto inmediato de la Capa 0:**
- Todo socio con **Solo CrossFit** (1/día o Full) → **0% ambigüedad**. Aunque *Musculación* esté abierta 06:00–22:00, el ingreso siempre va a la clase de *CrossFit*.
- Todo socio con **Solo Musculación** → **0% ambigüedad**. Aunque haya clase de *CrossFit* a esa hora, jamás suma al coach de *CrossFit*; solo suma a *Musculación* (si tiene coach asignado con regla de pago).
- **La ambigüedad queda aislada exclusivamente a socios con Planes Combinados ($\ge 2$ disciplinas).**

---

## 3. Capa 1 — Estrategias de Atribución y Control del Operador

### Principio Rector de Diseño (Decisión de Producto)
- **NUNCA preguntar al socio en el kiosco:** El ingreso del cliente final debe seguir siendo 100% fluido (solo CI/QR, sin pantallas extra ni decisiones que frenen la puerta).
- **Motor Automático (Strategy Pattern) + Sobreescritura Transversal del Operador:** El sistema ejecuta automáticamente la estrategia elegida (`PRIORITY_CASCADE`, `PREFERRED_SCHEDULE_MATCH` o `BEHAVIORAL_INFERENCE`), pero **en cualquier momento el operador/regente** (desde Recepción / bitácora o desde Evaluación `/staff`) puede **sobreescribir explícitamente** la disciplina (o marcar `Ambos`) en un ingreso puntual, pasando ese registro a estado `OPERATOR_OVERRIDE` con **prioridad absoluta** sobre el motor automático.

---

### Estrategia 1: `PRIORITY_CASCADE` — Cascada por Prioridad y Cupo Diario *(Cero fricción)*
- **Cómo funciona:** Evalúa los ingresos del socio en el día en orden cronológico aplicando la prioridad del plan (`1° CrossFit [cupo 1/día]`, `2° Musculación [libre]`):
  1. Si el ingreso cae dentro de un turno activo de `CrossFit` (con tolerancia pre-clase configurable, ej. `15 min` antes) **y** el socio aún no consumió su cupo diario de CrossFit (`0/1`) → **atribuye a `CrossFit`**.
  2. Si ya usó su cupo de CrossFit ese día (2.º ingreso) **o** entró en una hora sin clase de CrossFit → **atribuye automáticamente a `Musculación`**.
  3. Si entró **una sola vez** y usó ambas áreas sin volver a marcar → su ingreso queda en `CrossFit` (producto estrella) y el *Discipline Split* controla el monto justo.
- **Pros:** 0 clics extra para socio y recepcionista, 100% determinístico y auditable, escala a $N$ disciplinas.
- **Riesgo asumido:** Si un socio hace **Musculación en la mañana** (en hora de clase CrossFit) y **CrossFit en la noche**, la cascada cronológica los invierte (salvo que el operador lo corrija con `OPERATOR_OVERRIDE`). Si un día *solo* fue a Musculación en hora de CrossFit, le suma al coach de CrossFit.

---

### Estrategia 2: `PREFERRED_SCHEDULE_MATCH` — Horario Habitual Referencial + Retrospectiva Diaria *(Fricción mínima 1 vez al inscribir)*
- **Cómo funciona:** Usa la franja/turno habitual referencial registrada en la suscripción (`schedule_enforcement_mode = REFERENTIAL`, **sin bloquear la puerta**):
  - Como la evaluación (`GET /api/v1/compensation/evaluate`) analiza el día completo:
    1. Si el socio marcó dentro de su franja habitual de `CrossFit` (ej. `18:55`) → **gana prioridad absoluta para `CrossFit`**, incluso si antes marcó a las `10:00` (el de las `10:00` se atribuye limpiamente a `Musculación`!).
    2. Si ese día **no asistió** a su franja habitual (cambió de horario) o **no registró horario habitual** → degrada automáticamente a `PRIORITY_CASCADE` (o a `BEHAVIORAL_INFERENCE`).
- **Pros:** Resuelve con precisión el patrón *"Musculación mañana + CrossFit noche"* sin bloquear al cliente ni molestar en puerta; tolera clientes que omitan dar horario.
- **Riesgo asumido:** Requiere preguntar el horario referencial al vender y actualizarlo si el socio cambia de rutina.

---

### Estrategia 3: `BEHAVIORAL_INFERENCE` — Inferencia Heurística Explicable *(Inteligente, cero fricción)*
- **Cómo funciona:** Algoritmo **100% determinístico, auditable y en Java puro** (sin cajas negras) que puntúa (`0–100`) cada ingreso del día combinando **3 señales objetivas muy fuertes en CrossFit vs Musculación**:
  1. **Puntualidad de inicio de clase (*Class Start Clustering*):** Las clases dirigidas arrancan en punto (`07:00`, `18:00`, `19:00`). Quien llega en `[inicio - 15 min, inicio + 10 min]` (`06:50–07:08`) tiene puntaje alto para CrossFit; quien marca a las **`07:34`** (mitad de clase) con altísima probabilidad entró a **Musculación**.
  2. **Afinidad horaria histórica (últimos 30–60 días):** Aprende automáticamente la franja habitual del socio sin preguntarle nada (si el 80% de sus marcas son a las `19:00` y esporádicamente entra a las `10:00`, distingue ambas automáticamente).
  3. **Resolución por pares del mismo día (*Same-Day Best-Fit*):** Con 2 marcas el mismo día (`10:25` y `18:55`), el ingreso con mayor puntaje gana el cupo `1/día` de `CrossFit` y el otro pasa a `Musculación`.
  - **Semáforo de confianza en UI:** Muestra `Alta`, `Media` o `Revisar` con motivo legible (*"Llegó 5 min antes de clase 19:00 · Franja habitual"*), para que el operador aplique `OPERATOR_OVERRIDE` solo en casos dudosos.
- **Pros:** Cero fricción para socio y recepcionista; resuelve llegadas a mitad de clase (`07:35`) y *"Musculación mañana + CrossFit noche"* sin pedir horario.
- **Riesgo asumido:** En las primeras 1–2 semanas de un socio nuevo (*cold start*) depende de la Señal 1 (puntualidad) + respaldo `PRIORITY_CASCADE`. Sigue siendo probabilístico.

---

### Capacidad Transversal (Sobre Cualquier Estrategia): `OPERATOR_OVERRIDE` — Reclasificación Explícita del Operador *(100% Certeza)*
- **No compite con las estrategias 1–3; opera encima de todas ellas (precedencia #1):**
  - El motor corre con la estrategia configurada (`PRIORITY_CASCADE`, `PREFERRED_SCHEDULE_MATCH` o `BEHAVIORAL_INFERENCE`).
  - Cuando el **recepcionista, regente o administrador** sabe con certeza a qué ambiente entró un socio de plan combinado (en vivo desde `/subscriptions/reception` o al revisar `/staff`), puede fijar en **1 clic** la disciplina real (`CrossFit`, `Musculación` o `Ambos`) sobre ese `attendance_log`.
  - El registro pasa de estado `AUTO_ATTRIBUTED` a **`OPERATOR_OVERRIDE`** (guardando `attributed_discipline_id`, `secondary_discipline_id`, `attributed_by` y `attributed_at`) y el motor **siempre respeta ese valor con prioridad absoluta**.
  - **Nunca pregunta al cliente en el kiosco.**

---

### Evolución Obligatoria Multi-Tenant (Sprints Futuros — `PB-121`): `STRICT_SCHEDULE_LOCK` — Horario / Salón Fijo Restrictivo y Reservas
- **Por qué SÍ debe implementarse en el producto:** Aunque este primer cliente no desea restringir horarios inicialmente, **muchos otros gimnasios** (CrossFit con cupo por clase, Pilates, Spinning, Artes Marciales) **exigen control estricto** de disciplina, horario asignado, salón y/o aforo al ingresar.
- **Planificación:** Queda registrado formalmente como hito dedicado **`PB-121`** para sprints futuros, pero **Capa 0 (`membership_plan_disciplines` + `schedule_enforcement_mode`) ya deja la base de datos y contratos listos** para habilitar el bloqueo en `CheckInPolicyEngine` sin refactorizar el núcleo.

---

### Tabla Comparativa Ejecutiva

| Criterio | 1. `PRIORITY_CASCADE` | 2. `PREFERRED_SCHEDULE` | 3. `BEHAVIORAL_INFERENCE` | + Transversal `OPERATOR_OVERRIDE` | Futuro (`PB-121`) `STRICT_SCHEDULE_LOCK` |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Fricción al Socio** | Ninguna | Mínima (1 vez al inscribir) | Ninguna | **Ninguna** *(solo operador)* | Media–Alta (horario fijo / reserva) |
| **Fricción al Operador** | Ninguna | Baja (registrar horario) | Ninguna (revisar alertas) | Opcional (solo excepciones) | Baja (el sistema bloquea) |
| **Solo CrossFit / Solo Musc.** | **100%** *(Capa 0)* | **100%** *(Capa 0)* | **100%** *(Capa 0)* | **100%** | **100%** |
| **Resuelve "Musc. mañana + CF noche"** | ❌ (invierte) | ✅ | ✅ | ✅ (corrección 1-clic) | ✅ |
| **Detecta llegada mitad clase (`07:35`)** | ❌ | Parcial | ✅ | ✅ | ✅ |
| **Registra "1 ingreso = Ambos"** | Vía *Discipline Split* | Vía *Discipline Split* | Vía *Discipline Split* | ✅ Explícito (`Ambos`) | N/A (por clase) |
| **Escala a 3+ áreas / salones** | ✅ | ✅ | ✅ | ✅ | ✅ |

---

## 4. Capa 2 — Solución Matemática de Valorización (Multi-Ingreso y Planes Combinados)

### 4.1 Valor de Sesión en Plan Full (Acceso Ilimitado / Múltiples Ingresos por Día)
¿Cuánto vale cada sesión si un socio con **Plan Full (`Bs. 350/mes`)** entra **3 veces el mismo día** en 3 horarios distintos?

| Modo en Política (`SessionValuationBasis`) | Comportamiento Actual | Problema | Solución Propuesta (Configurable) |
| :--- | :--- | :--- | :--- |
| **`EFFECTIVE_ATTENDANCES`** *(Opción B — Prorrateo)* | $\text{VRS} = \frac{\text{Monto}_{\text{período}}}{\text{Asistencias válidas totales}}$ | Ninguno — **ya es matemáticamente exacto**. Si asiste 60 veces al mes en vez de 20, cada sesión vale $\frac{350}{60} = \text{Bs. } 5.83$ y los 3 coaches se reparten equitativamente el pago real del cliente. | Conservar tal cual (acotado por disciplina si hay *Discipline Split*). |
| **`ASSIGNED_CAPACITY`** *(Opción A — Divisor fijo ej. 26)* | $\text{VRS} = \frac{P}{\text{divisor}}$ por cada check-in | **Sobrepago grave:** 3 entradas/día × 26 días = `78 × Bs. 13.46 = Bs. 1,050` (**300%** del valor cobrado). | Añadir regla **`multiAccessCapMode`** en la política:<br>• **`DAILY_BUDGET_SPLIT` *(Recomendada)*:** El socio aporta máximo `1 cuota diaria` ($\frac{P}{\text{divisor}}$) por día calendario, repartida entre sus $k$ sesiones del día: $\text{VRS} = \frac{P / \text{divisor}}{k}$ (3 visitas el mismo día = $\frac{1}{3}$ cada coach).<br>• **`PERIOD_CAP`:** $\text{VRS} = \min\!\left(\frac{P}{\text{divisor}}, \frac{\text{Monto}_{\text{período}}}{\text{asistencias}}\right)$ (techo duro = 100% del plan).<br>• **`UNCAPPED`:** Tarifa fija sin tope (solo si el dueño asume explícitamente ese subsidio). |

### 4.2 Valor de Sesión en Plan Combinado (`CrossFit + Musculación`) — *Discipline Split (`0%`–`100%`)* + Alerta Inteligente Pre-Vuelo
Para que el pago del coach de CrossFit sea **justo, predecible e independiente** de cuántas veces el socio pase a pesas, el plan combinado soporta:

1. **`UNIFIED_POOL` (Bolsa única — default retrocompatible):** El precio completo (`Bs. 350`) se divide entre todas las asistencias del socio.
2. **`DISCIPLINE_SPLIT` (Reparto Económico Configurable `0%`–`100%` o Monto Fijo — *Recomendado*):**
   - El administrador asigna libremente el porcentaje (`0%` a `100%`, sumando `100%`) o el monto fijo de cada disciplina en el plan — **incluyendo explícitamente `100% / 0%`** (ej. `100% CrossFit / 0% Musculación` si el dueño considera Musculación un beneficio gratuito y quiere pagar al coach de CrossFit sobre el combo completo, o **`70% CrossFit / 30% Musculación`** = `Bs. 245 / Bs. 105` para proteger el margen de equipos de pesas).
   - **Trigger de Validación Inteligente Pre-Vuelo (al configurar el plan en `/subscriptions/plans`):**
     Reutilizando el mismo patrón de evaluación pre-vuelo del ERP (como `LifecycleImpactEvaluator` / avisos de solapamiento de `ADR-0041`), al guardar o editar un plan con disciplinas, el backend consulta `SchedulingPublicApi` para inspeccionar si cada disciplina tiene **turnos con colaboradores asignados** (`shift_templates` vigentes con `assigned_staff_id IS NOT NULL`) y políticas de compensación activas:
     - **Alerta A (Disciplina sin coach asignado con `% > 0`):** *"«Musculación» no tiene ningún colaborador asignado actualmente en Horarios y Turnos. El `30%` (`Bs. 105`) asignado a esta área quedará como margen del gimnasio (no se liquidará a ningún coach). ¿Deseas mantener `70% / 30%` o cambiar a `100% / 0%`?"* *(aviso claro, no bloqueante — permite confirmar intencionalmente cualquiera de las dos decisiones)*.
     - **Alerta B (Disciplina con coach en `SUBSCRIPTION_SESSION_SHARE` pero `% = 0`):** *"«CrossFit» tiene coaches con pago por valor de sesión, pero su peso en este plan es `0%`: sus asistencias de este plan valdrán `Bs. 0.00`."*

#### Ejemplo Numérico Comparativo (Combo `Bs. 350`, Coach CrossFit al `30%`, `EFFECTIVE_ATTENDANCES`)

| Escenario del mes | `UNIFIED_POOL` (Sin reparto) | `DISCIPLINE_SPLIT` `70% CF / 30% Musc` (`Bs. 245 / Bs. 105`) | `DISCIPLINE_SPLIT` `100% CF / 0% Musc` (`Bs. 350 / Bs. 0`) |
| :--- | :--- | :--- | :--- |
| **20 marcas CF + 0 marcas Musc** *(se queda en pesas con 1 marca)* | Base CF = `Bs. 350` → Coach **`Bs. 105.00`** | Base CF = `Bs. 245` → Coach **`Bs. 73.50`** *(justo)* | Base CF = `Bs. 350` → Coach **`Bs. 105.00`** *(intencional)* |
| **20 marcas CF + 20 marcas Musc** *(marca mañana y noche)* | Base CF = `Bs. 175` → Coach **`Bs. 52.50`** *(distorsionado)* | Base CF = `Bs. 245` → Coach **`Bs. 73.50`** *(estable)* | Base CF = `Bs. 350` → Coach **`Bs. 105.00`** *(estable)* |
| **Si Musculación suma coach por sesión (20%)** | Compiten por la misma bolsa | Coach CF `Bs. 73.50` + Coach Musc `Bs. 21.00` = **`Bs. 94.50`** | Alerta pre-vuelo avisa que Musc tiene `0%` |

---

## 5. Recomendación Arquitectónica Final (Strategy + Precedencia de Estado)

Implementar en `modules.compensation` un motor polimórfico **`AttendanceAttributionStrategy`** (`Map<AttributionMode, AttendanceAttributionStrategy>`, `architectural-governance.md` §5) gobernado por parámetro configurable (`scheduling.multidiscipline_attribution_mode`), respetando sin ciclos el DAG de `ADR-0041`:

1. **Orden estricto de precedencia por cada registro `attendance_log`:**
   1. **Estado `OPERATOR_OVERRIDE` (Precedencia #1 absoluta):** Si un operador/regente fijó explícitamente `attributed_discipline_id` (o `Ambos`), se usa ese valor sin pasar por heurísticas.
   2. **Plan Mono-Disciplina (Capa 0):** Si el plan solo incluye 1 disciplina, atribución 100% determinística directa.
   3. **Estrategia Automática Pluggable (para planes combinados $\ge 2$ disciplinas):**
      - **`PRIORITY_CASCADE`** *(Default de arranque)*: Cero fricción, 1.ª entrada en horario CrossFit → CrossFit hasta cupo diario; resto → Musculación.
      - **`PREFERRED_SCHEDULE_MATCH`**: Usa horario referencial en `customer_subscriptions` + vista del día completo (degrada a `PRIORITY_CASCADE` si no tiene horario).
      - **`BEHAVIORAL_INFERENCE`**: Puntualidad de inicio de clase + afinidad histórica 30–60d + mejor par del día, con semáforo de confianza para revisión rápida del operador.
2. **Deduplicación por `(customerId, resolvedDisciplineId)`:** Evita que una segunda marcación legítima en otra área dentro de `60 min` se pierda silenciosamente.
3. **Workaround inmediato Día 1 (antes de implementar `TASK-1125`):** Configurar hoy mismo el plan `CrossFit + Musculación` con `maxCheckinsPerDay = 2` (o ilimitado) para controlar la puerta sin bloqueos mientras confirmamos estas reglas con el cliente.

---

## 6. Guía de 5 Preguntas para la Reunión con el Cliente (10 min, sin tecnicismos)

1. **Pago en Musculación:** ¿El área de Musculación tendrá un coach que cobra por asistencia/sesión, o tendrá sueldo fijo / por hora / sin coach asignado?
   - *Si NO tiene pago por sesión, lo único crítico es que Musculación no distorsione (ni infle ni recorte) el pago de los coaches de CrossFit.*
2. **Valor del Combo (`CrossFit + Musculación`):** Si un socio paga el combo (ej. `Bs. 350`), ¿el porcentaje del coach de CrossFit debe calcularse sobre: *(a)* el valor equivalente a CrossFit (ej. `Bs. 250` / `70%` y el `30%` queda para la sala de pesas), o *(b)* el `100%` del combo (`100% CrossFit / 0% Musculación`)?
3. **Plan Full (múltiples entradas al día):** Si usan cálculo por días fijos del mes y un socio con Plan Full viene 3 veces en un mismo día, ¿prefieren repartir el valor del día entre los 3 coaches (`1/3` c/u) o usar prorrateo real por asistencias del mes?
4. **Cómo resolver cuándo un socio con Plan Combinado fue a CrossFit vs Musculación (sin preguntarle nada al socio en el kiosco):** ¿Qué modo prefieren activar?
   - *(A)* **Automático simple:** La 1.ª entrada en hora de clase siempre cuenta para CrossFit y la 2.ª para Musculación.
   - *(B)* **Automático inteligente:** El sistema analiza si llegó puntual al inicio de la clase y su horario habitual de los últimos meses (y marca los pocos casos dudosos para revisión).
   - *(C)* **Horario habitual referencial:** Preguntar al inscribirse a qué hora suele hacer CrossFit (sin restringirle la entrada si cambia de hora).
   - *(En cualquiera de los 3 casos, el recepcionista o regente siempre podrá corregir manualmente en 1 clic cualquier ingreso específico si sabe exactamente a qué ambiente entró).*
5. **Restricción futura de horarios/salones:** ¿Confirman que por ahora ningún plan bloqueará la puerta por horario/salón fijo (solo tope de entradas al día), o algún plan futuro sí requerirá horario estricto asignado?
