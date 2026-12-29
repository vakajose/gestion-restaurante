# Propuesta de Co-Diseño: Planes Multi-Disciplina, Multi-Ingreso Diario y Atribución de Compensaciones (`TASK-1111`)

> **Estado:** `BORRADOR DE CO-DISEÑO (Fase 1–2 SDD — Sin código implementado aún)`  
> **Prioridad Sprint 11:** `#2 Inmediata` (tras capacitación del primer cliente)  
> **Módulos involucrados (`ADR-0041`):** `modules.subscriptions`, `modules.scheduling`, `modules.compensation`  
> **Rama aislada de trabajo:** `docs/sprint11-multidiscipline-compensation`

---

## 1. Diagnóstico Forense del Sistema Actual (4 Hallazgos Críticos)

Al inspeccionar el código vigente de `ADR-0041` (`ShiftAttendanceEvaluator.java`, `SubscriptionSessionShareStrategy.java`, `AttendanceDeduplicator.java`, `SubscriptionPlan.java`), el sistema **solo soporta parcialmente** este escenario y presenta **4 brechas concretas** si el gimnasio activa mañana un área abierta de *Musculación* junto a *CrossFit*:

| # | Brecha detectada en código actual | Qué ocurre hoy en producción |
| :-: | :--- | :--- |
| **1** | **`membership_plans` no conoce `disciplines`** (`ShiftAttendanceEvaluator.java` L124–141) | Si *Musculación* se crea como `OPEN_AREA` (`06:00–22:00`), **todas** las clases de *CrossFit* (`07:00–08:00`, `18:00–19:00`) se solapan con *Musculación*. Hoy `resolveOpenDefaultShift()` redirige **el 100% de los ingresos** (¡incluso de socios con plan *Solo CrossFit*!) hacia el área abierta, dejando a los coaches de CrossFit en **0 asistencias**. |
| **2** | **Sobrepago en Planes Full Multi-Ingreso bajo `ASSIGNED_CAPACITY`** (`SubscriptionSessionShareStrategy.java` L99–104) | En **`EFFECTIVE_ATTENDANCES` (Opción B)** el sistema ya está protegido: si un socio paga Bs. 350 y va 3 veces/día (`78` ingresos), el VRS baja automáticamente a `350 / 78 = Bs. 4.49` (nunca paga > 100%). **Pero en `ASSIGNED_CAPACITY` (Opción A, divisor fijo ej. `26`)**, cada entrada vale `350 / 26 = Bs. 13.46`: con 78 ingresos suma **`Bs. 1,050` (300% de lo cobrado al cliente!)**. |
| **3** | **Distorsión económica en Planes Combinados (`CrossFit + Musculación`)** (`SubscriptionSessionShareStrategy.java` L112) | Supongamos: *Solo CrossFit* = `Bs. 250`, *Solo Musculación* = `Bs. 150`, *Combo* = `Bs. 350`. Sin reparto por disciplina:<br>• Si el socio marca **1 vez** (hace CrossFit y pasa a Musculación sin volver a marcar), el coach de CrossFit cobra % sobre **`Bs. 350`** (inflado con el valor de la sala de pesas).<br>• Si marca **2 veces** (mañana + noche), `globalValidAttendancesBySubscription` se duplica y la base de CrossFit cae a **`Bs. 175`** (menos que un plan Solo CrossFit de `Bs. 250`!). |
| **4** | **`AttendanceDeduplicator` ignora la disciplina** (`AttendanceDeduplicator.java` L36–47) | La ventana `scheduling.attendance_dedup_minutes` (default `60 min`) agrupa solo por `customerId`. Si un socio marca CrossFit a las `17:58` y vuelve a marcar para Musculación a las `18:55` (57 min después), el segundo ingreso legítimo **se descarta silenciosamente**. |

---

## 2. Arquitectura Propuesta: Separación en 3 Capas Ortogonales

La clave para soportar *CrossFit + Musculación* hoy —y escalar sin reescrituras mañana a 3 o más áreas (ej. *CrossFit + Musculación + Mobility/Boxeo*) o planes restrictivos— es **no mezclar control de puerta, atribución de área y valorización financiera**.

```mermaid
flowchart LR
    A["1. Check-in (Kiosco / Recepción)<br/>Control de puerta: plan vigente + tope diario"]
    B["2. Filtro Estructural Plan ↔ Disciplinas<br/>(Capa 0: 100% Determinístico)"]
    C{"¿Plan con >=2 disciplinas<br/>solapadas en esa hora?"}
    D["Atribución Directa<br/>(Solo CrossFit / Solo Musculación)"]
    E["3. AttendanceAttributionStrategy<br/>(Capa 1: Strategy Pattern Pluggable)"]
    F["4. Deduplicación por<br/>(Socio, Disciplina)"]
    G["5. Valorización Financiera<br/>(Capa 2: Plan Revenue Split + Multi-Access Cap)"]
    H["Evidencia Transparente<br/>Turno × Plan × Motivo de Atribución"]

    A --> B --> C
    C -- "No (80% de los casos)" --> D --> F
    C -- "Sí (Planes combinados)" --> E --> F
    F --> G --> H
```

### Capa 0 — Prerrequisito Estructural: Vínculo `Plan ↔ Disciplinas` (`membership_plan_disciplines`)
> *Ya previsto como gancho Etapa 2 en `ADR-0041` §2.6.*

Cada plan (`membership_plans`) puede declarar opcionalmente sus disciplinas permitidas (si no declara ninguna, se comporta igual que hoy para retrocompatibilidad total):

| Campo | Ejemplo: *Solo CrossFit* | Ejemplo: *Solo Musculación* | Ejemplo: *Combo CF + Musc* |
| :--- | :--- | :--- | :--- |
| `discipline_id` | CrossFit | Musculación | `1)` CrossFit · `2)` Musculación |
| `daily_limit` | `1` (o `NULL` en Full) | `NULL` (ilimitado) | CrossFit: `1` · Musculación: `NULL` |
| `attribution_priority` | `1` | `1` | CrossFit: `1` (estrella) · Musculación: `2` |
| `revenue_weight_pct` *(opcional)* | `100%` | `100%` | CrossFit: `70%` (o monto base `Bs. 250`) · Musculación: `30%` (`Bs. 100`) |

**Efecto inmediato de la Capa 0:**
- Todo socio con **Solo CrossFit** (1/día o Full) → **0% ambigüedad**. Aunque *Musculación* esté abierta 06:00–22:00, el ingreso siempre va a la clase de *CrossFit*.
- Todo socio con **Solo Musculación** → **0% ambigüedad**. Aunque haya clase de *CrossFit* a esa hora, jamás suma al coach de *CrossFit*; solo suma a *Musculación* (si tiene coach asignado con regla de pago).
- **La ambigüedad queda aislada exclusivamente a socios con Planes Combinados ($\ge 2$ disciplinas).**

---

## 3. Capa 1 — 5 Alternativas de Atribución para Planes Combinados

Para cuando un socio con **Plan Combinado (`CrossFit + Musculación`)** marca ingreso en un horario donde **ambas áreas** están activas:

### Estrategia 1: `PRIORITY_CASCADE` — Cascada por Prioridad y Cupo Diario *(Cero fricción)*
- **Cómo funciona:** Evalúa los ingresos del socio en el día en orden cronológico aplicando el orden de prioridad del plan (`1° CrossFit [cupo 1/día]`, `2° Musculación [libre]`):
  1. Si el ingreso cae dentro de un turno activo de `CrossFit` (con tolerancia configurable pre-clase, ej. `15 min` antes) **y** el socio aún no consumió su cupo diario de CrossFit (`0/1`) → **se atribuye a `CrossFit`**.
  2. Si ya usó su cupo de CrossFit ese día (2.º ingreso) **o** entró en una hora sin clase de CrossFit → **se atribuye automáticamente a `Musculación`**.
  3. Si entró **una sola vez** y usó ambas áreas sin volver a marcar → su ingreso queda en `CrossFit` (el área con coach pagado por sesión) y el *Revenue Split* evita pagarle de más.
- **Pros:** 0 clics extra en recepción, 0 pasos extra al socio, 100% determinístico y explicable, funciona hoy mismo con el kiosco CI/QR, escala a $N$ disciplinas por prioridad/cupo.
- **Contras / Riesgo asumido:** Si un socio con plan combinado hace **Musculación en la mañana** (justo en hora de clase CrossFit) y **CrossFit en la noche**, la cascada cronológica asignaría el ingreso de la mañana al coach de la mañana y el de la noche a Musculación (invertido). También si un día *solo* fue a Musculación en hora de CrossFit, le suma al coach de CrossFit.

---

### Estrategia 2: `PREFERRED_SCHEDULE_MATCH` — Horario Habitual Referencial + Retrospectiva Diaria *(Fricción mínima 1 vez al inscribir)*
- **Cómo funciona:** En la suscripción del socio (`customer_subscriptions`), el administrador puede registrar opcionalmente la **franja horaria habitual por disciplina** (ej. *"CrossFit habitual: 19:00–20:00"*). **Es 100% referencial** (no bloquea la puerta si viene a otra hora).
  - Como la evaluación (`GET /api/v1/compensation/evaluate`) corre con vista completa de todos los ingresos del día:
    1. Si el socio ingresó dentro de su franja habitual de `CrossFit` (ej. `18:55`) → **gana prioridad absoluta para `CrossFit`**, incluso si antes marcó a las `10:00` (el de las `10:00` pasa limpiamente a `Musculación`!).
    2. Si ese día **no asistió** a su franja habitual (cambió de horario por un día) o **no declaró horario habitual** → degrada automáticamente a `PRIORITY_CASCADE` (o a `BEHAVIORAL_INFERENCE`).
- **Pros:** Resuelve con precisión el patrón *"Musculación en la mañana + CrossFit en la noche"* sin molestar al cliente en cada ingreso ni bloquearle el acceso. Si un cliente omite dar horario, no falla.
- **Contras / Riesgo asumido:** Requiere preguntar el horario habitual al vender el plan y actualizarlo si el socio cambia su rutina mensual.

---

### Estrategia 3: `BEHAVIORAL_INFERENCE` — Inferencia Heurística Explicable *(Inteligente, cero fricción)*
- **Cómo funciona:** Algoritmo **100% determinístico, auditable y en Java puro** (sin cajas negras) que asigna un puntaje (`0–100`) de probabilidad de CrossFit a cada ingreso del día usando **3 señales físicas muy fuertes en un box de CrossFit**:
  1. **Señal de Puntualidad de Clase (*Class Start Clustering* — peso fuerte):** Las clases dirigidas de CrossFit arrancan en punto (ej. `07:00`, `18:00`, `19:00`). Un socio de CrossFit llega en `[inicio - 15 min, inicio + 10 min]` (ej. `06:50–07:08`). Quien marca a las **`07:34`** (mitad de clase) con altísima probabilidad entró a **Musculación**!
  2. **Señal de Afinidad Horaria Histórica (últimos 30–60 días):** El motor observa en qué franjas suele marcar ese socio. Si el 80% de sus marcas son alrededor de las `19:00` y esporádicamente marca a las `10:00`, **aprende automáticamente su horario habitual sin preguntárselo**.
  3. **Resolución Global de Pares del Día (*Same-Day Best-Fit*):** Si el socio marcó 2 veces el mismo día (`10:25` y `18:55`), compara ambos puntajes: el de `18:55` (puntual a inicio de clase + habitual) toma el cupo `1/día` de `CrossFit`, y el de `10:25` va a `Musculación`.
  - **Transparencia en UI:** Cada ingreso inferido muestra un chip de confianza (`Alta`, `Media`, `Revisar`) y su motivo legible (*"Llegó 5 min antes de clase 19:00 · Franja habitual del socio"*), permitiendo al admin revisar solo los pocos casos `Revisar`.
- **Pros:** Cero fricción para socio y recepcionista; resuelve *"Musculación a mitad de hora"* (`07:35`) y *"Musculación mañana + CrossFit noche"* automáticamente; funciona sin capturar horarios en ventas.
- **Contras / Riesgo asumido:** Durante las primeras 1–2 semanas de un socio nuevo (*cold start*) depende sobre todo de la Señal 1 (puntualidad de inicio) + respaldo `PRIORITY_CASCADE`. Sigue siendo probabilístico (el admin asume un pequeño margen de error en casos límite).

---

### Estrategia 4: `EXPLICIT_CAPTURE_AND_OVERRIDE` — Confirmación Explícita Ligera *(Certeza del 100%)*
- **Cómo funciona:** Persiste `attributed_discipline_id` (y opcionalmente `secondary_discipline_id` para `"Ambos"`) en `attendance_logs` con `attribution_source` (`AUTO_SINGLE_PLAN`, `KIOSK_SELECTED`, `RECEPTION_SELECTED`, `MANUAL_OVERRIDE`). Opera en **2 modalidades activables por separado o juntas**:
  - **4A — Selector 1-Toque en Kiosco con Auto-Timeout (solo para planes combinados):**
    - Socios con plan mono-disciplina entran sin ver nada extra (0 fricción).
    - Solo si el socio tiene plan combinado y hay $>1$ área activa, la pantalla de bienvenida muestra 3 botones táctiles grandes: **`[🏋️ CrossFit]`** · **`[💪 Musculación]`** · **`[🔥 Ambos]`** con **cuenta regresiva automática (ej. 4 seg → confirma `CrossFit` por defecto)** para jamás trabar la fila.
  - **4B — Etiquetado/Reclasificación Manual por Recepción o Regente:**
    - En `/subscriptions/reception` (bitácora en vivo) o `/staff` (Evaluación), filtro rápido *"Solo ingresos de planes combinados"* para que el operador marque o corrija en 1 clic `CrossFit` / `Musculación` / `Ambos` antes de liquidar.
- **Pros:** **100% de certeza real** (única alternativa capaz de registrar con seguridad *"entró 1 vez e hizo Ambos"*); auditable sin discusiones con coaches; cero impacto en el 80% de socios de plan simple.
- **Contras:** Introduce un pequeño hábito operativo (1 toque del socio o revisión del recepcionista); en el kiosco el socio podría equivocarse de botón (mitigable porque Recepción lo ve en vivo y puede corregirlo).

---

### Estrategia 5: `STRICT_SCHEDULE_LOCK` — Horario Fijo Obligatorio / Reserva de Clase *(Referencia futura)*
- **Cómo funciona:** El socio fija o reserva su clase de CrossFit y el kiosco restringe el ingreso si está fuera de su turno reservado.
- **Evaluación:** **Descartada para esta fase** porque contradice el objetivo comercial actual del gimnasio de no complicar al cliente. Queda registrada como posible **Etapa 3** cuando el gimnasio crezca en volumen y requiera control de aforo estricto por clase.

---

### Tabla Comparativa Ejecutiva (Para co-diseño y presentación al cliente)

| Criterio | 1. `PRIORITY_CASCADE` | 2. `PREFERRED_SCHEDULE` | 3. `BEHAVIORAL_INFERENCE` | 4. `EXPLICIT_CAPTURE` (Kiosco / Manual) |
| :--- | :---: | :---: | :---: | :---: |
| **Fricción al Socio** | Ninguna | Mínima (1 vez al inscribir) | Ninguna | Muy baja (1 toque opcional con auto-timeout) |
| **Fricción al Recepcionista** | Ninguna | Baja (capturar horario) | Ninguna (revisar alertas bajas) | Baja–Media (corregir solo combinados) |
| **Precisión en "Solo CrossFit / Solo Musc"** | **100%** *(vía Capa 0)* | **100%** *(vía Capa 0)* | **100%** *(vía Capa 0)* | **100%** *(vía Capa 0)* |
| **Resuelve "Musc. mañana + CF noche"** | ❌ (invierte) | ✅ | ✅ | ✅ |
| **Detecta llegada a mitad de clase (`07:35`)** | ❌ | Parcial | ✅ | ✅ |
| **Registra "1 ingreso = Ambos"** | Solo vía *Revenue Split* | Solo vía *Revenue Split* | Solo vía *Revenue Split* | ✅ Explícito (`Ambos`) |
| **Escala a 3+ áreas / disciplinas** | ✅ (por prioridad y cupo) | ✅ (por franja preferida) | ✅ (por score multi-área) | ✅ (botones dinámicos) |

---

## 4. Capa 2 — Solución Matemática de Valorización (Multi-Ingreso y Planes Combinados)

### 4.1 Valor de Sesión en Plan Full (Acceso Ilimitado / Múltiples Ingresos por Día)
¿Cuánto vale cada sesión si un socio con **Plan Full (`Bs. 350/mes`)** entra **3 veces el mismo día** en 3 horarios distintos?

| Modo en Política (`SessionValuationBasis`) | Comportamiento Actual | Problema | Solución Propuesta (Configurable) |
| :--- | :--- | :--- | :--- |
| **`EFFECTIVE_ATTENDANCES`** *(Opción B — Prorrateo)* | $\text{VRS} = \frac{\text{Monto}_{\text{período}}}{\text{Asistencias válidas totales}}$ | Ninguno — **ya es matemáticamente exacto**. Si asiste 60 veces al mes en vez de 20, cada sesión vale $\frac{350}{60} = \text{Bs. } 5.83$ y los 3 coaches se reparten equitativamente el pago real del cliente. | Conservar tal cual (acotado por disciplina si hay *Revenue Split*). |
| **`ASSIGNED_CAPACITY`** *(Opción A — Divisor fijo ej. 26)* | $\text{VRS} = \frac{P}{\text{divisor}}$ por cada check-in | **Sobrepago grave:** 3 entradas/día × 26 días = `78 × Bs. 13.46 = Bs. 1,050` (**300%** del valor cobrado). | Añadir regla **`multiAccessCapMode`** en la política:<br>• **`DAILY_BUDGET_SPLIT` *(Recomendada)*:** El socio aporta máximo `1 cuota diaria` ($\frac{P}{\text{divisor}}$) por día calendario, repartida entre sus $k$ sesiones del día: $\text{VRS} = \frac{P / \text{divisor}}{k}$ (3 visitas el mismo día = $\frac{1}{3}$ cada coach).<br>• **`PERIOD_CAP`:** $\text{VRS} = \min\!\left(\frac{P}{\text{divisor}}, \frac{\text{Monto}_{\text{período}}}{\text{asistencias}}\right)$ (techo duro = 100% del plan).<br>• **`UNCAPPED`:** Tarifa fija sin tope (solo si el dueño asume explícitamente ese subsidio). |

### 4.2 Valor de Sesión en Plan Combinado (`CrossFit + Musculación`) — *Plan Revenue Split*
Para que el pago del coach de CrossFit sea **justo e independiente** de si el socio marca 1 o 2 veces al día, el plan combinado soporta dos modos configurables:

1. **`UNIFIED_POOL` (Bolsa única — default retrocompatible):** Los `Bs. 350` se tratan como una sola bolsa dividida entre todas las asistencias del socio. *(Simple, pero sensible a cuántas veces marca Musculación).*
2. **`DISCIPLINE_SPLIT` (Reparto Económico por Disciplina — *Recomendado para Combos*):** El administrador asigna el peso económico de cada área en el plan (por `%` o monto fijo), por ejemplo sobre un Combo de **`Bs. 350`**:
   - **CrossFit:** `70%` (`Bs. 245`) — o fijo `Bs. 250`
   - **Musculación:** `30%` (`Bs. 105`) — o fijo `Bs. 100`

#### Ejemplo Numérico Comparativo (Socio con Combo `Bs. 350`, Coach CrossFit al `30%`, `EFFECTIVE_ATTENDANCES`)

| Escenario del mes | Sin *Revenue Split* (`UNIFIED_POOL`) | Con *Revenue Split* (`70% CF = Bs. 245` / `30% Musc = Bs. 105`) |
| :--- | :--- | :--- |
| **Socio hace 20 CrossFit + 0 marcas Musc** *(se queda en pesas con la misma marca)* | Base CF = `Bs. 350` → Coach cobra **`Bs. 105.00`** *(inflado con el valor de pesas)* | Base CF = `Bs. 245` → Coach cobra **`Bs. 73.50`** *(justo e idéntico al valor de CrossFit)* |
| **Socio hace 20 CrossFit + 20 marcas Musc** *(marca mañana y noche)* | Base CF = `Bs. 175` (350/40×20) → Coach cobra **`Bs. 52.50`** *(castigado por usar pesas)* | Base CF = `Bs. 245` → Coach cobra **`Bs. 73.50`** *(estable e inmune a cuántas veces marcó pesas)* |
| **Si Musculación también tuviera coach por sesión (20%)** | Competirían por la misma bolsa | Coach CF cobra `30%` de `Bs. 245` (`Bs. 73.50`) + Coach Musc cobra `20%` de `Bs. 105` (`Bs. 21.00`) = **`Bs. 94.50`** total (100% predecible) |

---

## 5. Recomendación Arquitectónica: Strategy Pattern Pluggable (Las 3 Estrategias + Override Transversal)

En lugar de atar el negocio a una sola suposición rígida, proponemos implementar una interfaz cerrada **`AttendanceAttributionStrategy`** en `modules.compensation` (inyectada polimórficamente vía `Map<AttributionMode, AttendanceAttributionStrategy>`, cumpliendo `architectural-governance.md` §5) junto con un parámetro configurable por sucursal/plan (`scheduling.multidiscipline_attribution_mode`):

1. **Pre-regla Universal (precedencia #0 — siempre activa en todas las estrategias):**
   - Si el plan tiene **1 sola disciplina** → atribución determinística directa (Capa 0).
   - Si el registro en `attendance_logs` ya tiene una **`attributed_discipline_id` explícita** (porque el socio tocó el botón en el kiosco **o** el recepcionista/regente lo corrigió manualmente) → **se respeta siempre con 100% de precedencia**.
2. **Las 3 Estrategias Pluggables recomendadas para implementar:**
   - **Estrategia #1 — `PRIORITY_CASCADE`** *(Default de arranque inmediato)*: Cero fricción, ideal para el día 1 si el gimnasio quiere simplicidad absoluta asumiendo que la 1.ª entrada en horario CrossFit corresponde a CrossFit.
   - **Estrategia #2 — `PREFERRED_SCHEDULE_MATCH`**: Activable si el gimnasio decide registrar el horario habitual referencial de CrossFit del socio (degrada limpiamente a `PRIORITY_CASCADE` si falta dato o cambió de horario ese día).
   - **Estrategia #3 — `BEHAVIORAL_INFERENCE`**: Motor heurístico explicable (puntualidad de inicio de clase + afinidad histórica 30–60d + mejor par del día) con semáforo de confianza (`Alta`/`Media`/`Revisar`) en la pantalla de Evaluación.
3. **Capacidad Transversal Opcional (`EXPLICIT_CAPTURE`):**
   - **Botón de reclasificación manual en 1 clic** (en Recepción / Evaluación para corregir excepciones de planes combinados, incluyendo marcar `"Ambos"`).
   - **Switch opcional de Kiosco** (`gym.kiosk_prompt_multidiscipline_enabled`, default `false`): si el cliente mañana decide que prefiere el toque rápido en pantalla con auto-timeout de 4s para planes combinados, solo enciende el parámetro sin tocar código!

> **Impacto Modular Spring Modulith (Cero ciclos en el DAG de `ADR-0041`):**
> - `modules.subscriptions` guarda `membership_plan_disciplines` (referencia por UUID `discipline_id`, validada vía `SchedulingPublicApi` — ya permitido por el DAG de `ADR-0041`!) y las columnas opcionales `attributed_discipline_id`, `secondary_discipline_id`, `attribution_source` en `attendance_logs` + `preferred_schedules_json` (opcional) en `customer_subscriptions`.
> - `modules.compensation` ejecuta `AttendanceAttributionStrategy` (leyendo `GrantedAttendanceRecordDto` + `CalendarShiftDto`), deduplica por `(customerId, disciplineId)` y aplica `PlanRevenueSplit` + `MultiAccessCapMode` en `SubscriptionSessionShareStrategy`.
> - **Control de puerta inmediato mientras tanto (Workaround Día 1 que mencionaste):** Hoy mismo pueden crear el plan `CrossFit + Musculación` con `maxCheckinsPerDay = 2` (o ilimitado) para operar la puerta sin bloqueos mientras definimos qué estrategia activan para el primer corte de liquidación!

---

## 6. Guía de 5 Preguntas para la Reunión con el Cliente (10 min, sin tecnicismos)

Para validar rápidamente mañana con el dueño del gimnasio y cerrar la configuración ideal:

1. **Pago en Musculación:** ¿El área de Musculación tendrá un coach que cobra por asistencia/sesión, o tendrá sueldo fijo / por hora / sin coach asignado?
   - *Si NO tiene pago por sesión, el problema se simplifica a la mitad: solo importa no inflar ni recortar al coach de CrossFit.*
2. **Valor del Combo (`CrossFit + Musculación`):** Si un socio paga el combo (ej. `Bs. 350`), ¿el porcentaje del coach de CrossFit se calcula sobre el valor equivalente a CrossFit (ej. `Bs. 250` / `70%`) o sobre el precio total del combo (`Bs. 350`)?
3. **Plan Full (múltiples entradas al día):** Si usan cálculo por días fijos del mes y un socio con Plan Full viene 3 veces en un mismo día, ¿prefieren repartir el valor del día entre los 3 coaches (`1/3` c/u) o usar prorrateo real por asistencias del mes?
4. **Fricción aceptable para el socio con Plan Combinado:** ¿Qué prefieren?
   - *(A)* **Cero clics** (el sistema decide solo: por prioridad CrossFit primero, o inteligentemente por puntualidad de inicio de clase + historial del socio).
   - *(B)* **Preguntar horario habitual** de CrossFit al inscribir (solo referencial, no bloquea).
   - *(C)* **Un toque rápido en la pantalla del kiosco** solo para socios con plan combinado (`CrossFit` / `Musculación` / `Ambos`, con confirmación automática en 4 segundos).
5. **Revisión antes de pagar:** ¿El administrador/regente quiere poder corregir manualmente en pantalla algún ingreso puntual de plan combinado antes de cerrar el pago del mes? *(Recomendación: sí, siempre disponible como respaldo).*
