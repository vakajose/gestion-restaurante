# Corte funcional para la salida a producción

> **Estado:** CONFIRMADO el 02/01/2027. Propuesto el 01/01/2027. El ingeniero eligió salir **con almacenes y mostrador** (opción A de §2) sin cambiar niveles. Las opciones marcadas en P1 y P2 siguen siendo recomendaciones.

## 1. Criterio

| Nivel | Significado | Cuándo |
|---|---|---|
| **P0** | Puede frenar la operación, perder datos o dinero, o abrir un hueco de seguridad | Antes de salir (**el corte**) |
| **P1** | Afecta dinero, stock o trabajo diario, pero tiene un procedimiento alterno | Primeras semanas, al inicio del backlog |
| **P2** | Mejora o caso poco frecuente | Backlog |
| **P3** | Producto futuro y deuda técnica | Backlog |

En cada tabla, **✔** marca la opción recomendada. *Sin código* es un procedimiento o una configuración.

## 2. Decisión principal: qué versión sale

La última parte de `TASK-1128` (Supervisión de Ventas, almacenes, mostrador y sus cuadres) está construida y probada, pero **solo en su rama, todavía fuera de `develop`**, y nadie la ha validado con el trabajo real del cliente. La última versión publicada es `v1.1.1`.

| Opción | A favor | En contra |
|---|---|---|
| **✔ A. Salir con almacenes y mostrador**, después de la validación P0-3 | Es lo que el cliente pidió y evita un segundo cambio de forma de trabajo | Estrena conteo al abrir y al cerrar el primer día |
| **B. Salir con lo que hay en `develop`** y entregar el resto en una segunda versión | Menos cambios al arrancar; no hay que separar nada | Una segunda actualización de la base y un segundo cambio de forma de trabajo. Tampoco sale Supervisión de Ventas |

Con la opción B no aplican P0-6, la parte de *Contar el Mostrador* de P0-5 ni `TASK-1149`, `1150` y `1153`.

### Lo que ya se comprobó

Actualizar una base con datos de prueba desde `v1.1.1` (12 migraciones) y desde `develop` (7): el stock total, el Kardex y los pedidos quedan iguales, y el turno que estaba abierto sigue vendiendo y se cierra. **No se probó con los datos reales del cliente.** No se sabe desde aquí qué versión está instalada en producción.

## 3. P0: el corte

Casi todo es preparación y verificación, no desarrollo.

| # | Pendiente | Qué pasa si se omite | Opciones |
|---|---|---|---|
| P0-1 | **Seguridad de los servidores** (`TASK-1144`, `TASK-1145`) | Las rutas internas de diagnóstico no se bloquean en los sitios del sistema, y el proxy instalado tiene fallos críticos conocidos | **✔** Aplicarlo con el despliegue · Aplicarlo antes a mano. Solo por orden del ingeniero |
| P0-2 | **Respaldo y ensayo de la actualización** | Sin respaldo no hay vuelta atrás: la base no se devuelve sola a la versión anterior | **✔** Ensayar sobre una copia del respaldo real y guardar otro justo antes · *Sin código:* solo el respaldo manual |
| P0-3 | **Validación con el caso real** | Un paso que no calza frena la caja el primer día | **✔** Recorrer con el cliente: abrir jornada, abrir turno, vender, contar, cerrar y supervisar · Recorrerlo solo el ingeniero |
| P0-4 | **Cerrar turnos y resolver gastos pendientes** antes de actualizar | Los gastos pendientes pasan a ser solicitudes que impiden cerrar el turno; un turno abierto se cierra sin conteo de mostrador | *Sin código:* **✔** actualizar fuera de horario con todo cerrado |
| P0-5 | **Permisos de los roles propios** | Un cajero con rol propio no puede contar ni cerrar; algunos roles pierden *Supervisión* | **✔** Asignarlos en Roles tras actualizar (ya decidido) · Darlos automáticamente en la actualización |
| P0-6 | **Preparar el mostrador** | Todo lo que tenga saldo en el mostrador se cuenta en cada cierre; un producto de venta directa en 0 y con cupo sale *Agotado*, aun con *Avisar y permitir* | *Sin código:* **✔** cargar el stock real y pasar al almacén lo que no se vende ni se usa en recetas. Con caja por cajero, crear un mostrador para cada uno |
| P0-7 | **Controles previos a publicar** | Se publica algo sin revisar | **✔** Pasar a `develop`, análisis de seguridad, E2E y etiqueta `rc` en staging. Antes, cargar el secreto `OCI_VM1_KNOWN_HOSTS` en `staging` y `production` |

Los turnos ya cerrados aparecerán **En revisión** tras actualizar (decidido el 31/12/2026).

## 4. P1: primeras semanas

| Pendiente | Impacto | Opciones |
|---|---|---|
| Una **devolución en efectivo** puede superar el efectivo en caja | Dinero | *Sin código:* **✔ ahora**, el supervisor mira el efectivo antes de autorizar · **✔ después**, avisar en pantalla · Bloquear |
| **Vuelta atrás y respaldo automáticos** al desplegar (`TASK-1141`) | Continuidad | **✔** Construirlo · *Sin código:* respaldo y vuelta atrás a mano |
| **Elegir el lugar al recibir** mercadería (`TASK-1149`) | Stock; hoy todo entra al mostrador | **✔** Construirlo · *Sin código:* trasladar a mano |
| **Qué se cuenta al cerrar** y si es obligatorio (`TASK-1150`) | Tiempo de cada cierre | Seguir contando todo · **✔** Contar solo lo de venta directa · Hacerlo opcional por empresa |
| **Ingredientes en el mostrador** (`TASK-1153`) | Un ingrediente sin cargar queda en negativo y pide explicar un 0 al cerrar | **✔** Sacarlos del mostrador · Descontar solos del almacén · *Sin código (vigente):* cargarlos en el mostrador |

## 5. P2: mejoras y casos poco frecuentes

| Pendiente | Opciones |
|---|---|
| Publicar sola la mercadería en el catálogo (`TASK-1118`) | **✔** Por empresa, apagado en restaurantes · *Sin código:* publicarla a mano |
| Se puede archivar una disciplina usada en un plan | **✔** Avisar al archivar · Bloquear · *Sin código:* revisar el reparto antes |
| Membresía recuperada tarde que nace vencida (`TASK-1140`) | *Sin código:* **✔** iniciar en la fecha de recuperación (ya es configurable) · Avisar |
| Venta sin descontar, contada y anulada: stock corto (`TASK-1140`) | *Sin código:* **✔** registrar la entrada como sobrante · Corregirlo en el sistema |
| Turnos cruzados de un colaborador entre sucursales (`TASK-1140`) | Avisar en pantalla · *Sin código:* **✔** filtrar por colaborador |
| Etiquetas que se salen en la vista semanal (`TASK-1140`) | **✔** Ajustar el diseño · *Sin código:* vista Cronológica |
| Corregir un ingreso de un período ya pagado (`TASK-1148`) | **✔** Analizarlo antes de construir · *Sin código:* bono o descuento en el siguiente corte |
| Sumarse a un mostrador ocupado (`TASK-1151`) | **✔** Por configuración · *Sin código:* un mostrador por cajero |
| Ventanas emergentes en Catálogo, Menús del día, Personal y Plantillas | **✔** Revisarlas al trabajar cada módulo · Una tarea solo para eso |
| Cierre sin haber verificado el mostrador al abrir | **✔** Dejarlo así · No permitir vender hasta verificar |
| Venta sin conexión de un turno anterior aparece como sobrante | **✔** Revisarlo en el historial · Descontarla de la base del turno actual |
| Supervisor que vende en el turno de otro | **✔** Dejarlo así · Avisar de qué mostrador se vende |
| Reposición: cuándo se ofrece y de qué almacén se toma | **✔** Dejarlo así · Ofrecerla siempre y elegir el origen |
| Dos cajeros que abren a la vez el mismo mostrador (`TASK-1152`) | **✔** Dejarlo así (decidido) · Índice único |

## 6. P3: producto futuro y deuda técnica

Sin opciones por ahora: se analizan cuando se prioricen.

- **Producto:** landing (`TASK-1106`), Telegram (`TASK-1109`), asistente y parámetros en la Wiki (`TASK-1113`, `TASK-1114`), novedades y notificaciones (`TASK-1119`, `TASK-1120`), qué va por empresa o sucursal (`TASK-1146`), ampliación de compensaciones (`PB-120`).
- **Calidad y plataforma:** E2E en el pipeline (`TASK-1142`), análisis de código y dependencias (`TASK-1143`), vulnerabilidades restantes del proxy, hexagonal en el resto del backend (`TASK-1129`), `TASK-1022`, `TASK-1063`, `TASK-1101`, `TASK-1102`, `TASK-1107`, `TASK-1108`, `BUG-1101`.
- **Observaciones técnicas sin tarea:** una prueba de stock falló una vez sin repetirse; no se midió el costo del tope de cupo en listas grandes; la aplicación pesa más que el límite configurado (930 kB sobre 500 kB).

## 7. Aplicado

El 02/01/2027 el corte P0 quedó en [`docs/tasks.md`](../../tasks.md) (`TASK-1155` a `TASK-1160` y `P0-1`). El resto pasó al backlog de producto: P1 a [`PB-123`](../product_backlog/01_prioridad_p1_alta.md#pb-123), P2 a [`PB-124`](../product_backlog/02_prioridad_p2_media.md#pb-124) y P3 a [`PB-125`](../product_backlog/03_prioridad_p3_baja_futuro.md#pb-125).
