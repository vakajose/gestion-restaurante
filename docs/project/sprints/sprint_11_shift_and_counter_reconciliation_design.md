# Sprint 11 — Turnos, Mostrador, Almacenes y Autorizaciones (`PB-122`, `TASK-1134`)

> **Estado:** `CONFIRMADA` por el ingeniero el 31/12/2026, incluida la migración hexagonal (P8). La interfaz se construye tras validar los prototipos.
> **Decisión de arquitectura:** [ADR-0045](../../adr/0045_shift_counter_reconciliation_and_warehouses.md).
> **Origen:** sesión de co-diseño del 31/12/2026. Reemplaza las secciones 2.1 a 2.3 de [sprint_11_client_uat_and_warehouse_design.md](./sprint_11_client_uat_and_warehouse_design.md).

## 1. Problema y objetivo

Hoy un turno solo cuadra dinero, los estados del cierre son ambiguos y Finanzas reparte la revisión en cuatro vistas. Objetivo: un turno que cuadra **caja y mostrador**, un único lugar para revisarlo y consolidarlo, y restricciones de stock **solo** para quien usa Inventario.

### 1.1 Fallos actuales que el diseño corrige

| Fallo verificado en código | Consecuencia |
|---|---|
| Con cajas individuales, si no tienes turno se usa el de otro cajero | Ventas en la caja equivocada |
| `closeShift` no comprueba de quién es el turno | Un cajero puede cerrar la caja de otro |
| La venta ignora el turno enviado y usa el activo al llegar | Ventas sin conexión caen en el turno siguiente |
| Una venta sobre un turno no abierto no suma y no avisa | Descuadre invisible |
| La devolución de una anulación modifica turnos cerrados o consolidados | Cambia un cuadre ya certificado |
| El cierre rellena el efectivo esperado y descarta las observaciones | El conteo no es ciego y se pierde la nota |
| El botón de cerrar jornada dice que consolida, pero no lo hace | Turnos sin consolidar |
| Un permiso de cajero puede abrir y cerrar jornadas | Falta de control |
| `inventory.deduction_mode` anula a `inventory.allow_negative_stock` | Un parámetro visible sin efecto |

## 2. Glosario

| Término | Significado |
|---|---|
| **Jornada** | Día operativo de la sucursal. La abre y cierra un supervisor o administrador |
| **Turno** | Trabajo de caja de una o varias personas dentro de una jornada |
| **Cuadre** | Comparación entre lo esperado y lo contado. Un turno tiene hasta dos: caja y mostrador |
| **Mostrador** | Lugar desde donde se vende (`COUNTER`) |
| **Almacén** | Lugar de reserva (`STORAGE`) |
| **Reposición** | Traslado de almacén a mostrador al abrir la jornada |
| **Extracción** | Traslado de almacén a mostrador pedido durante el turno; requiere autorización |
| **Consolidar** | Aprobación final del turno completo |

## 3. Turno y cuadres

```mermaid
stateDiagram-v2
    [*] --> Abierto : abrir turno
    Abierto --> EnCierre : iniciar cierre (sin autorizaciones pendientes)
    EnCierre --> Abierto : cancelar o liberar (supervisor)
    EnCierre --> EnRevision : confirmar todos los cuadres
    EnRevision --> Devuelto : devolver caja o mostrador
    Devuelto --> EnRevision : cajero corrige y confirma
    EnRevision --> Consolidado : consolidar
    Consolidado --> EnRevision : reabrir (supervisor, con motivo)
    Consolidado --> [*]
```

1. **Una consolidación por turno**, con dos cuadres que se devuelven por separado. El que no se devuelve queda bloqueado.
2. **En cierre** muestra una etiqueta amarilla y bloquea ventas y movimientos de todos los participantes. El avance se guarda: el cajero puede retomar o cancelar. Un supervisor puede liberarlo; quedan registrados quién y por qué.
3. **Solo las autorizaciones pendientes bloquean el cierre.** Aprobadas y rechazadas lo liberan.
4. **Conteo ciego en caja y mostrador.** La diferencia aparece después de confirmar. El servidor tampoco envía lo esperado antes de ese momento.
5. **Compartido:** el primero que abre el turno abre el mostrador; el último cuenta y cierra. Todos los participantes ven el turno cerrado.
6. **Propio:** solo lo cierra su dueño. El supervisor puede hacerlo como excepción registrada.
7. **La modalidad se guarda en el turno al abrirlo**, para que cambiar el parámetro no altere turnos anteriores. Se muestra como *Común* o *Propia*.
8. **Consolidar todos** actúa solo sobre turnos sin diferencias. Los demás se revisan uno a uno y exigen una nota.
9. **Cerrar la jornada** con turnos en revisión pide doble confirmación, los lista y los consolida. Los turnos abiertos, en cierre o devueltos la bloquean.

### 3.1 Cálculos

- **Caja:** `esperado = fondo inicial + ventas en efectivo − gastos aprobados − devoluciones en efectivo`.
- **Mostrador, por producto:** `esperado = inicial verificado + entradas − salidas − ventas + reingresos por anulación`.
- **Diferencia** en ambos: `contado − esperado`.

### 3.2 Casos límite

| Caso | Regla |
|---|---|
| **P1.** Mostrador devuelto cuando el turno siguiente ya vende | El cajero corrige la cantidad anotada y explica el motivo; no vuelve a contar, porque el stock ya cambió |
| **P2.** Momento en que el conteo ajusta el inventario | Al consolidar, y sumando o restando **la diferencia**, no reemplazando el stock. Así no se pisan ventas del turno siguiente |
| **P3.** Venta sin conexión que llega después del cierre | Va a su turno original. Si está en revisión o devuelto, recalcula lo esperado y lo avisa. Si está consolidado, queda como incidencia para el supervisor, sin modificarlo |
| **P4.** Cerrar con ventas sin sincronizar en el equipo | El equipo no permite iniciar el cierre hasta sincronizar |
| **P5.** Anular una venta de un turno que ya no está abierto | Siempre con autorización previa. El turno original no cambia; el dinero sigue las reglas de §3.3 |

### 3.3 Devoluciones por anulación
Toda devolución requiere autorización previa.

| Medio | Tratamiento |
|---|---|
| **Efectivo** | Sale de la caja del turno abierto actual y resta de su efectivo esperado |
| **Digital, sale de la cuenta del negocio** | Se registra como salida digital del turno abierto actual. No afecta al efectivo esperado |
| **Digital, la asume el administrador** | Se devuelve fuera del sistema y no afecta a ningún turno |

- **El cajero** elige el medio de devolución (efectivo o digital) como parte de la solicitud.
- **Quien autoriza**, si aprueba una devolución digital, decide si se descuenta de la caja digital del turno del cajero o si la asume fuera del sistema. Debe elegir; no hay una opción preseleccionada.
- En los tres casos queda registro de la venta, el monto, el medio, la opción elegida, quién la solicitó, quién la autorizó y cuándo. También aparece en el detalle de devoluciones.

**Anulación sin turno abierto (decidido el 31/12/2026):** la decide el administrador. Si decide devolver, abre un turno, registra la devolución y lo cierra; queda bajo su responsabilidad. Su autorización es automática si tiene el permiso.

Reglas de construcción (aceptadas el 31/12/2026):
- Toda devolución se registra en un turno abierto, también la que asume el administrador, que no cambia importes.
- Con caja compartida, si un cajero la tiene abierta, ese es el turno abierto y la devolución se registra allí.
- La autoaprobación sigue la regla de los gastos (`finance.expense_allow_self_approval`): el administrador siempre; quien solo tiene permiso de aprobar, si el parámetro lo permite. `finance.require_supervisor_pin_cancel` sigue sin leerse.

### 3.4 Conteo del mostrador (decidido el 31/12/2026)

- Para continuar el cierre hay que anotar **todos** los productos del mostrador; ninguno queda sin contar.
- Si el cajero anota **0** en un producto, debe explicar el motivo antes de continuar. El conteo es ciego, así que se pide aunque lo esperado también fuera 0.

## 4. Mostrador y almacenes

### 4.1 Cuándo se activa
Solo si la empresa usa Inventario **y** tiene productos del catálogo vinculados. En otro caso no aparecen mostrador, almacenes, pasos ni límites: manda solo el cupo de la lista de ventas, sin tope superior.

### 4.2 Jerarquía de cantidades
`Almacenes → Mostrador → Cupo de la lista de ventas`

- El catálogo muestra lo disponible en el mostrador.
- El cupo de un producto vinculado no puede superar el stock del mostrador. **Construido el 01/01/2027 para los productos de venta directa:** lo disponible es el menor entre el cupo restante y lo que hay en el mostrador de quien vende, sin cambiar el cupo definido. Vale también con *Avisar y permitir*. No aplica con *No controlar*, con cupo ilimitado (∞) ni a ventas hechas sin conexión, que ya se cobraron. Los platos con receta están pendientes de decisión (§11).
- Nunca se extrae de un almacén más de lo que tiene.

### 4.3 Política al agotarse
Una sola opción: **Bloquear**, **Avisar y permitir** o **No controlar**. Se define en la Empresa y se puede ajustar por Sucursal y por Producto; gana la más específica. Reemplaza a los dos parámetros actuales.

**P6.** Equivalencia inicial: el modo estricto pasa a *Bloquear* y el permisivo a *Avisar y permitir*. Los ajustes por producto existentes se conservan.

Si una venta no logra descontar inventario, aparece como **incidencia** en el cuadre en lugar de perderse en un registro técnico.

### 4.4 Stock inicial del mostrador (parámetro por sucursal)

| Valor | Comportamiento |
|---|---|
| **A. Último cierre** (predeterminado) | Parte de lo contado en el último cierre |
| **B. Reposición automática** | Aplica la configuración guardada. Sin configuración, actúa como A |
| **C. Todo el stock** | Pasa todo el almacén al mostrador. Es lo natural si solo existe el mostrador |

Los traslados se marcan como *automáticos*. El cajero **siempre verifica el mostrador al abrir**; las diferencias quedan anotadas desde el inicio y no se cargan a su turno.

### 4.5 Reposición al abrir la jornada
Es un paso de *Abrir jornada*, después de elegir la lista de ventas, con tres salidas: **Confirmar**, **Ajustar en Inventario** (y volver) y **Continuar sin reponer**.

- **Configuración diaria por mostrador:** la primera vez se proponen 10 productos con 5 unidades, o el máximo disponible. Usa los más vendidos o, en negocios nuevos, una selección cualquiera. El administrador la edita y la guarda.
- La cantidad significa **completar hasta**, no sumar.
- Inventario ejecuta el traslado. La jornada guarda si se hizo, quién y cuándo.
- **Mostrador pequeño:** la tabla completa se revisa en el drawer.
- **Mostrador grande:** el drawer muestra un resumen (productos, unidades y sin stock suficiente), un bloque destacado que sugiere ir a Inventario y solo los productos que requieren atención. Se puede confirmar o continuar allí mismo. El límite inicial es más de 20 productos, configurable (confirmado el 31/12/2026).

### 4.6 Mostradores individuales
El mostrador pertenece al **puesto** (Mostrador 1, 2…), no a la persona. El cajero elige uno libre al abrir; el último usado aparece seleccionado. Hay un turno activo por mostrador, las ventas descuentan de él y el cupo de la lista es común a la sucursal. El uso compartido es configurable y viene activado: es la *Modalidad de Concurrencia de Turnos*. Con turnos individuales, **quien no tiene un mostrador libre no puede abrir turno**, aunque la sucursal tenga uno solo (decidido el 01/01/2027). Aplica solo donde hay cuadre de mostrador (§4.1). Dejar que un cajero se sume a un mostrador ya ocupado queda para más adelante (`TASK-1151`).

## 5. Autorizaciones

- **Tipos:** gasto menor, anulación de venta y extracción de almacén. *Nueva solicitud* pide el tipo y sus datos. Desaparece la sección Gastos.
- **En la pantalla del cajero:** PIN del supervisor. El teclado cambia el orden de los números en cada apertura y admite teclado físico. *Autorizar todas* muestra la lista y el total, y pide un solo PIN.
- **En la sesión del administrador:** aprueba una o todas sin PIN.
- El cuadre de mostrador lista las extracciones aprobadas y rechazadas, tanto al cajero como al administrador. Solo las ejecutadas suman a lo esperado.

## 6. Pantallas

### 6.1 Caja (cajero)
Chips: **Ventas y Pedidos · Mostrador · Autorizaciones · Mis Turnos**. *Mostrador* solo aparece según §4.1.

**Cierre de turno:** es un flujo de todo el turno, no de *Mostrador*. Se abre como subnivel de Caja: los chips se contraen y el menú muestra **← Volver a Caja | Cierre de turno · Paso 2 de 3**. Volver guarda el avance y el turno sigue *En cierre*.

### 6.2 Supervisión de Ventas (administrador)
> Nombre elegido el 31/12/2026. Aparece en el menú, no como título de la página, porque la opción activa ya se lee en el Topbar.

Reemplaza a "Finanzas y Arqueos" en la misma dirección. Chips: **Jornadas · Turnos · Autorizaciones**. Se retiran Abrir turno, Cerrar turno y Registrar gasto.

| Sección | Contenido |
|---|---|
| **Jornadas** (entrada) | Aviso superior si quedan turnos de días anteriores; jornada de hoy con lo que falta para cerrarla; sus turnos; jornadas anteriores, una fila por día |
| **Turnos** | Turnos de cualquier fecha, con *En revisión* por defecto. Columnas: cajero, horario, ventas, caja, mostrador, estado y acción. Indicadores: por revisar, con diferencia, total faltante y total sobrante |
| **Autorizaciones** | Mismas tarjetas que en Caja, filtro por tipo y *Autorizar todas* |

### 6.3 Revisión de un turno
Una sola vista reemplaza a las cuatro actuales. Muestra los cuadres de caja y mostrador lado a lado, cada uno con su nota y su botón de devolver; debajo, ventas, gastos, devoluciones, productos y movimientos de almacén. Permite imprimir el acta y consolidar. Ocupa el módulo; *Devolver* abre un drawer relativo que pide el motivo. El cajero usa la misma vista en *Mis Turnos*, sin acciones de administrador. Es un subnivel: **← Volver a Turnos | Turno de Ana Rojas · En revisión**.

**Tablas:** jornadas anteriores, turnos y cada lista del detalle llevan paginación. En móvil se muestran como filas apiladas ([Design System §9](../../sdd/05_design_system.md)).

### 6.4 Prototipos
Validados el 31/12/2026:

- **Devoluciones:** solicitud de anulación, devoluciones del turno (escritorio y móvil) y autorizaciones con PIN.
- **Supervisión de Ventas:** Jornadas, Turnos y Revisión de un turno, con sus dos versiones móviles. En móvil, cada cuadre muestra también la nota del cajero.

**Etapas 4 y 5 (decidido el 31/12/2026):** se construyen directamente con el Design System v3, sin validar antes prototipos en Stitch. Las pantallas de cierre y apertura de la tabla sirven de referencia; el cierre en móvil debe incluir la nota, *Cancelar cierre* y quién lo inició, y el conteo debe listar las extracciones aprobadas y rechazadas (§5).

Proyecto de Stitch `TectonERP` (`1983076949992787988`), con `Tecton Claro — Design System v3`. Si hay dos versiones de una pantalla, vale la indicada aquí.

| Pantalla | Identificador |
|---|---|
| Jornadas | `58ab106f0c1d4a6b83bceea92956eb4e` |
| Turnos | `8e540397d631488f8b8b17d64550a045` |
| Revisión de un turno | `5f97511d36e54169a58d74ab2cc6aa40` |
| Cierre con conteo ciego | `26805811d3c44efeb275dec4451d82d2` |
| Autorizaciones con PIN | `029f3d87c7934cfd9f2456505840d21d` |
| Apertura de jornada, mostrador pequeño | `e94e4195661f410aaf7fa11071dd8633` |
| Apertura de jornada, mostrador grande | `626e4f64d2304c9b8e0bd454d55f1409` |
| Móvil: Turnos | `3ebabb0a8603415cb7290f1641ebeb47` |
| Móvil: Revisión | `9378a0b294bd4dbea95ea3526f62e285` |
| Móvil: Cierre | `c96871b89bff409490a54c39d92ef520` |
| Anular venta: solicitud con medio de devolución | `de2029da62fb4efb9d528d0f342c07d1` |
| Revisión de un turno: devoluciones | `98dca89c16f843a18aedf197fe59e7ef` |
| Móvil: devoluciones | `1587b4c1272b4bb0b90cfd3ee8ecf8e4` |

## 7. Permisos y Backoffice

| Acción | Permiso | Cajero | Gerente | Administrador |
|---|---|:---:|:---:|:---:|
| Abrir y cerrar turno, contar caja | `finance:shifts` | Sí | Sí | Sí |
| Ver, verificar y contar su mostrador | `inventory:counter_count` *(nuevo)* | Sí | Sí | Sí |
| Solicitar extracción | `inventory:extraction_request` *(nuevo)* | Sí | Sí | Sí |
| Aprobar gastos | `finance:expenses_approve` o `finance:shifts_supervisor` | No | Sí | Sí |
| Aprobar anulaciones y extracciones | `finance:shifts_supervisor` | No | Sí | Sí |
| Abrir y cerrar jornada, liberar, devolver y consolidar | `finance:shifts_supervisor` | No | Sí | Sí |
| Reponer y trasladar | `inventory:transfer` *(nuevo)* | No | Sí | Sí |
| Administrar almacenes y mostradores | `inventory:warehouses_manage` *(nuevo)* | No | No | Sí |

- El cajero no recibe costos ni el resto del inventario, tampoco en las respuestas del servidor.
- La migración asigna los permisos nuevos a los roles estándar; los personalizados no se tocan.
- `FINANCE_REPORTS` pasa a exigir `finance:shifts_supervisor` en lugar de `finance:reports` y se llama "Supervisión de Ventas". Se añade el programa `INVENTORY_WAREHOUSES`.
- Se actualizan menú, tour, Wiki y constructor de menús del Backoffice. `OrderController` deja de usar dos permisos inexistentes.

## 8. Arquitectura

### 8.1 Estructura y límites

```mermaid
flowchart LR
    subgraph FIN["modules.finance"]
        FD["domain<br/>Turno, Cuadre, Jornada"]
        FA["application<br/>casos de uso y puertos"]
        FP["api<br/>CounterReconciliationPort<br/>AuthorizationApprovedEvent"]
        FA --> FD
        FA --> FP
    end
    subgraph INV["modules.inventory"]
        ID["domain<br/>Almacén, Traslado, Reposición, Política"]
        IA["application<br/>casos de uso y puertos"]
        II["infrastructure<br/>adaptador del cuadre y listener"]
        IA --> ID
        II --> IA
    end
    II -. "implementa / escucha" .-> FP
```

- Caja define el puerto e Inventario lo implementa. **Caja nunca importa Inventario.**
- El Kardex guarda el turno y la autorización como identificadores, sin conocer sus reglas.
- Sin adaptador o sin productos vinculados, el puerto responde *no aplica* y el turno solo tiene cuadre de caja.

### 8.2 Patrones

| Patrón | Problema que resuelve |
|---|---|
| **State** | Ciclo de vida del turno; las transiciones ilegales no se pueden ejecutar |
| **Strategy** | Stock inicial A, B o C |
| **Política pura** | Resolver Producto → Sucursal → Empresa al agotarse |
| **Handler por tipo** | Autorizaciones; se añade la extracción al mecanismo existente |
| **Puerto y adaptador** | Cuadre de mostrador entre Caja e Inventario |

### 8.3 Hexagonal: código nuevo y existente
**Nuevo, obligatorio:** cuadres, almacenes, traslados, reposición y política de stock.

**Existente:** consultado según `architectural-governance.md` §12. **Aprobada la opción 1.**

| | Opción 1: migrar turno, jornada y autorizaciones | Opción 2: mantener la estructura actual |
|---|---|---|
| **Alcance** | `CashShiftService` (1.003 líneas), `CashShift`, `ShiftAuthorizationService`, `ShiftAuthorization` y sus handlers. Gastos conserva su estructura | Los estados nuevos se añaden a las clases actuales |
| **Beneficio** | Reglas de dinero probadas sin base de datos; servicio dividido por caso de uso | Menos cambios al inicio |
| **Riesgo** | Regresiones en caja, ventas y anulaciones. Se reduce migrando primero, con las pruebas actuales en verde y sin cambiar el comportamiento | Un servicio ya grande crece más y mezcla dos estilos en el mismo flujo |

**Motivo:** el rediseño cambia justamente esas reglas y evita rehacerlas dos veces.

## 9. Modelo de datos

```mermaid
erDiagram
    branch_service_sessions ||--o{ cash_shifts : agrupa
    cash_shifts ||--|{ shift_reconciliations : "caja y mostrador"
    cash_shifts ||--o{ shift_participants : "quién operó"
    cash_shifts ||--o{ shift_events : "historial"
    cash_shifts ||--o{ refund_records : "devoluciones"
    inventory_warehouses ||--o{ branch_stock : contiene
    inventory_warehouses ||--o{ kardex_movements : registra
    inventory_warehouses ||--o{ inventory_count_sessions : cuenta
    inventory_warehouses ||--o{ replenishment_items : "configuración diaria"

    cash_shifts {
        varchar status "OPEN, CLOSING, IN_REVIEW, RETURNED, CONSOLIDATED"
        varchar sharing_mode "SHARED, INDIVIDUAL"
        uuid counter_id "UUID lógico, opcional"
    }
    shift_reconciliations {
        uuid shift_id
        varchar kind "CASH, COUNTER"
        varchar status "PENDING, CONFIRMED, RETURNED"
        text cashier_notes
        text return_reason
    }
    shift_participants {
        uuid shift_id
        uuid user_id
    }
    shift_events {
        uuid shift_id
        varchar event_type
        uuid actor_id
        text reason
        timestamptz occurred_at
    }
    inventory_warehouses {
        uuid branch_id
        varchar name
        varchar warehouse_type "COUNTER, STORAGE"
        boolean is_default_sales_point
    }
    replenishment_items {
        uuid warehouse_id
        uuid inventory_item_id
        numeric target_quantity "completar hasta"
    }
    refund_records {
        uuid order_id "UUID lógico"
        uuid shift_id "turno abierto donde se registra"
        varchar method "CASH, DIGITAL"
        varchar source "DRAWER, BUSINESS_ACCOUNT, EXTERNAL"
        numeric amount
        uuid authorization_id
    }
    kardex_movements {
        uuid warehouse_id
        uuid cash_shift_id "UUID lógico"
        uuid authorization_id "UUID lógico"
        boolean is_automatic
    }
```

- **Stock:** `branch_stock` pasa a ser único por empresa, sucursal, **almacén** y producto. El total de la sucursal es la suma.
- **Parámetros nuevos:** uso compartido del mostrador, stock inicial (A, B o C) y política al agotarse. `inventory.require_counter_count_on_shift_close` ya no se crea: el cuadre es parte del cierre cuando aplica.

### 9.1 Migración (desde `V64`, en pasos)
1. Crear en cada sucursal con inventario un Mostrador y un Almacén. **Todo el stock y los lotes actuales pasan al Mostrador**, para no interrumpir ventas.
2. **P7.** Los turnos cerrados sin consolidar pasan a *En revisión*, solo con cuadre de caja. Los consolidados y abiertos conservan su estado.
3. Sembrar permisos y programas.
4. Actualizar `local_data/test-data/`.

## 10. Verificación

| Nivel | Qué se prueba |
|---|---|
| 1 | Transiciones del turno, cálculos de §3.1, estrategias A, B y C, política de stock y reposición |
| 2 | Vista de revisión, cierre ciego, teclado PIN, apertura de jornada y chips según inventario |
| 3 | Permisos y propiedad del turno, puerto Caja–Inventario, casos P1 a P5, los tres tipos de devolución, concurrencia, migración y ArchUnit de `domain` |
| 4 | Jornada completa con inventario y sin él |

## 11. Construcción por etapas

Cada etapa se entrega verificada y utilizable.

1. **Prototipos** en Stitch, proyecto `TectonERP` (§6.4), para validación del ingeniero. Las filas para móvil ya están construidas y aplicadas en Caja (`TASK-1135`).
2. **Turno:** migración hexagonal sin cambiar comportamiento (hecha, `TASK-1136`); estados nuevos, cierre ciego y propiedad (hechos, `TASK-1137`). Devoluciones (§3.3 y P5) hechas en `TASK-1128`. De los permisos (§7), los de almacenes y los de Supervisión de Ventas se construyen con sus etapas (3 a 5), porque aún no hay pantallas que proteger.
3. **Supervisión de Ventas:** jornadas, turnos, revisión única y autorizaciones. **Construida el 31/12/2026** (`V68`). Lo que depende del mostrador (columna *Mostrador*, indicador de *Reposición* y las listas *Productos* y *Movimientos de almacén*) llega con las etapas 4 y 5.

**Decisiones de la etapa 3:**
- *Autorizar todas* deja fuera las devoluciones digitales, porque en cada una hay que elegir de dónde sale el dinero (§3.3). La pantalla lo avisa.
- Se conservan la búsqueda y el filtro por medio de pago de las ventas, la reimpresión de tickets y la exportación a CSV del detalle y de la lista de turnos.
- El cajero ve en *Mis Turnos* la misma revisión, sin acciones.

**Caso sin definir, pendiente de decisión (criticidad media):** al cerrar la jornada, §3.9 dice que los turnos en revisión se consolidan, pero §3.8 exige una nota si hay diferencia. De momento se consolidan los cuadrados; los que tienen diferencia siguen *En revisión* con la jornada cerrada. Alternativas: (A) dejarlo así, recomendada; (B) pedir una nota en la confirmación y consolidar todos con ella; (C) sin función nueva, no dejar cerrar la jornada hasta revisar uno por uno los que tienen diferencia. **Decidido por el ingeniero el 31/12/2026:** A, dejarlo así.
4. **Almacenes:** mostradores, almacenes, traslados y política de stock. **Construida el 31/12/2026** (`V69`, `V70`) sin prototipos Stitch, a pedido del ingeniero, sobre Design System v3.

**Decisiones de la etapa 4:**
- Las ventas y la disponibilidad usan solo el mostrador principal; el total de la sucursal no cambia con un traslado.
- En el producto, *Al agotarse* ofrece lo definido en la sucursal, bloquear o avisar y permitir. *No controlar* es el tipo de producto sin inventario que ya existía.
- Lo vencido sigue gobernado por la política de lotes vencidos.

**Casos sin definir, pendientes de decisión:**
- **Dónde entra la mercadería** (compras, carga inicial, importación y sobrantes), criticidad media porque decide qué queda a la venta. De momento entra al mostrador, como antes. Alternativas: (A) elegir el lugar en cada recepción, con el mostrador por defecto, recomendada; (B) que entre al almacén y se traslade; (C) sin función nueva, recibir en el mostrador y trasladar a mano. **Decidido el 31/12/2026:** A, elegir el lugar al recibir (`TASK-1149`).
- **Vender solo stock vencido con *Avisar y permitir***, criticidad media por seguridad alimentaria. De momento se bloquea mientras la política de vencidos sea bloquear. Alternativas: (A) dejarlo así y usar la política de vencidos para permitirlo, recomendada; (B) que *Avisar y permitir* también venda lo vencido. **Decidido el 31/12/2026:** A, dejarlo así.
5. **Cuadre de mostrador:** verificación al abrir, conteo al cerrar, extracción y reposición. **Verificación, conteo, extracción, reposición y mostradores propios construidos el 31/12/2026** (`V71` a `V74`). Las ventas que no descontaron stock (§4.3) aparecen como aviso en la revisión del turno.

**Decisiones del conteo (etapa 5):**
- Hay cuadre de mostrador cuando la empresa tiene productos del catálogo enlazados a inventario.
- El cajero verifica una vez al abrir; las diferencias heredadas quedan anotadas y no se cargan a su turno.
- Al cerrar se anotan todos los productos del mostrador a ciegas; un cero exige explicar el porqué (confirmado por el ingeniero).
- Caja y mostrador se devuelven por separado. Corregir el mostrador exige una nota y no obliga a recontar.
- Con diferencia en el mostrador, el turno no cuenta como cuadrado y consolidarlo exige nota.
- Permiso `inventory:counter_count` para Encargado de sucursal y Cajero, además de los administradores.

**Decisiones de la extracción:**
- Se pide desde un turno abierto, la decide quien supervisa turnos y el stock pasa al mostrador principal al aprobarse. No se puede pedir ni aprobar más de lo que hay en el almacén.
- *Nueva solicitud* ofrece gasto menor, anulación (lleva a Ventas para elegirla) y extracción. La sección *Gastos* de Caja desaparece; los gastos pendientes se resuelven en *Autorizaciones* y los del turno se ven en su revisión.
- El Kardex guarda el turno y la autorización. El envase o lote sigue las reglas de los traslados.

**Decisiones de la reposición:**
- El paso aparece al abrir la jornada con *Reposición automática* (según la configuración guardada) o *Todo el stock*. Con *Último cierre*, el valor por defecto, no se mueve nada.
- La propuesta de 10 productos con 5 unidades se ve al configurar el mostrador en Inventario; solo cuenta cuando se guarda.
- Si se continúa sin reponer, o el traslado falla, la jornada queda abierta y se puede reponer después desde *Jornadas*.
- El registro (hecha o no, quién y cuándo) vive en Inventario, ligado a la jornada.

**Casos sin definir de la reposición, pendientes de decisión:**
- **Cuándo se ofrece el paso**, criticidad media-baja: con el valor por defecto nadie lo ve hasta cambiar el parámetro. Alternativas: (A) dejarlo así, recomendada; (B) ofrecerlo siempre que haya una configuración guardada; (C) sin función nueva, activar *Reposición automática* en cada sucursal.
- **Varios almacenes**, criticidad baja: se toma de ellos en el orden de la lista. Alternativas: (A) dejarlo así, recomendada; (B) elegir el almacén de origen en la configuración.

**Casos sin definir del conteo, pendientes de decisión:**
- **Qué se cuenta**, criticidad media-alta porque define el trabajo de cada cierre. De momento, todos los productos del mostrador, incluidos los ingredientes que la migración dejó allí (en un restaurante, carne o queso por kilo). Alternativas: (A) dejarlo así; (B) contar solo lo que se vende directamente, recomendada; (C) sin función nueva, trasladar los ingredientes al almacén, aunque las recetas solo descuentan del mostrador. **Decidido el 31/12/2026:** A, por ahora todo lo del mostrador, ingredientes incluidos; es suficiente para el cliente. Se revisará en `TASK-1150`.
- **Cierre sin haber verificado al abrir**, criticidad baja. La pantalla lo pide y avisa en Ventas, pero el servidor no bloquea la venta; se toma como base el stock del sistema. Alternativas: (A) dejarlo así, recomendada; (B) no permitir vender hasta verificar.
- **Roles propios sin el permiso nuevo**, criticidad media. Un cajero con un rol creado por la empresa no puede contar ni cerrar hasta que se le asigne *Contar el Mostrador*. Alternativas: (A) asignarlo a mano en Roles, sin función nueva, recomendada; (B) que la migración lo dé a todo rol que hoy cierra turnos. **Decidido el 31/12/2026:** A, se asigna a mano en Roles.
- **Venta sin conexión de un turno anterior** que llega durante el siguiente, criticidad baja: puede aparecer como sobrante en el turno en curso. Alternativas: (A) revisarlo con el historial, sin función nueva, recomendada; (B) descontarla de la base del turno en curso.
**Mostradores propios (`V74`), cómo quedaron:** *uso compartido* es la *Modalidad de Concurrencia de Turnos* que ya existía. En modalidad individual, y donde hay cuadre de mostrador, cada turno toma uno libre al abrir (preseleccionado el último que usó el cajero), y sus ventas, anulaciones, conteo y extracciones van a ese mostrador. La disponibilidad al vender se mira en el mostrador del turno propio de quien vende. Ingresos de mercadería, cargas iniciales y reposición automática no cambian.

**Casos sin definir de los mostradores propios, pendientes de decisión:**
- **Modalidad individual con un solo mostrador**, criticidad media-alta: si dos turnos lo comparten, un faltante aparece en los dos y no se sabe de quién es. **Decidido el 01/01/2027:** el sistema impide abrir el segundo turno; el administrador crea a mano un mostrador por cajero. Construido (`OwnCounters`).
- **Supervisor que vende sobre el turno de otro cajero**, criticidad baja: la disponibilidad se mira en el mostrador principal (o en el suyo), pero la salida se descuenta del mostrador del turno. Alternativas: (A) dejarlo así, recomendada; (B) avisar en Ventas desde qué mostrador se está vendiendo.

**Casos hallados en el tope del cupo y en los turnos propios:**
- **Ingredientes de receta en el mostrador**, criticidad alta porque genera fricción y puede detener ventas. Toda venta descuenta del mostrador, ingredientes incluidos: si un ingrediente está en el almacén, o el turno usa un segundo mostrador, con *Bloquear* el plato se rechaza y con *Avisar y permitir* el mostrador queda en negativo. Observación del ingeniero: no son productos de venta directa y no deberían tener que declararse allí. **Decidido (01/01/2027): de momento la opción C**, la más simple y sin función nueva: los ingredientes se dejan en el mostrador, con *Avisar y permitir*, y los platos con receta no limitan su cupo. Consecuencia: un ingrediente con saldo negativo aparece en el conteo del cierre y pide anotar 0 con su motivo. Opciones para más adelante (`TASK-1153`):
  - **A. Ingredientes fuera del mostrador** (la recomendada): la receta descuenta del almacén y, si no alcanza, de lo que quede en el mostrador principal; *Bloquear* mira toda la sucursal. El mostrador (traslados, tope y cuadre) queda solo para venta directa; lo que se vende directo y además es ingrediente sigue en él. No se declaran, trasladan ni cuentan, y no importa cuántos mostradores haya. Cambia la decisión de contar los ingredientes al cerrar.
  - **B. Mostrador y almacén:** descuenta primero del mostrador del turno y lo que falte sale del almacén solo. Nada se declara y el cuadre no cambia, pero lo que haya en el mostrador se sigue contando.
- **Dos cajeros que abren en el mismo instante**, criticidad baja: ambos podrían tomar el mismo mostrador, porque no hay un índice que lo impida. **Decidido (01/01/2027):** se deja así por ser casi improbable; queda como `TASK-1152`, sin prioridad.

6. **Cierre:** E2E afectadas de `TASK-1131`, manuales, Wiki y documentación técnica. **Hecho el 31/12/2026:** E2E `47/47` sobre base limpia, manuales del restaurante, Wiki y diagrama del ciclo de turno. El manual del gimnasio y el tour guiado no necesitaron cambios.

**Tareas afectadas:** `TASK-1126` y `TASK-1128` se amplían; `TASK-1118` espera a los almacenes. Sin impacto en `BUG-1105`, `BUG-1109` y `TASK-1123`.

**Fuera de alcance:** traslados entre sucursales, venta de un mismo turno desde varios mostradores y contabilidad de diferencias.

## 12. Puntos confirmados el 31/12/2026

| | Punto | Sección |
|---|---|---|
| P1 | Mostrador devuelto: corregir lo anotado, sin recontar | 3.2 |
| P2 | El inventario se ajusta al consolidar, por diferencia | 3.2 |
| P3 | Ventas sin conexión tardías van a su turno original | 3.2 |
| P4 | No cerrar con ventas sin sincronizar | 3.2 |
| P5 | Con autorización previa; efectivo desde el turno abierto y digital según la opción elegida | 3.3 |
| P6 | Equivalencia de los parámetros de stock actuales | 4.3 |
| P7 | Turnos cerrados actuales pasan a *En revisión* | 9.1 |
| P8 | Migrar turno, jornada y autorizaciones a hexagonal | 8.3 |
