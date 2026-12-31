---
title: "Especificación — Recuperación de descuentos y membresías fallidas"
category: "sprint"
status: "aprobado"
date: "2026-12-31"
tags:
  - inventory
  - subscriptions
  - outbox
  - sprint-11
---

# Recuperación de descuentos y membresías fallidas (`TASK-1138`)

Decisión de arquitectura: [ADR-0046](../../adr/0046_failed_event_recovery.md). Aprobado el 31/12/2026. Construido.

## 1. Problema

Al cobrar una venta, Inventario descuenta el stock y Membresías activa el plan en procesos aparte. Si uno falla, el evento queda sin completar en `event_publication` y nada lo reintenta. La venta es correcta, pero el stock queda más alto o el socio sin su plan.

Hay un segundo riesgo: anular una venta cuyo descuento falló **devuelve al stock algo que nunca salió**.

## 2. Decisiones del usuario (31/12/2026)

| Tema | Decisión |
|---|---|
| Fallas anteriores a esta mejora | No se recuperan. El stock se corrige con un conteo físico. |
| Producto contado después de la venta | No se descuenta. Queda una nota con la fecha del conteo. |
| Alcance | Inventario y membresías. Estadísticas, auditoría y altas de empresa quedan fuera. |
| Inicio de una membresía recuperada | Parámetro `gym.recovered_subscription_start`: **fecha de pago** (por defecto) o fecha de activación. Se guarda el valor vigente al fallar; cambiarlo después solo afecta a fallas nuevas. |
| Quién resuelve tras 5 intentos | La plataforma ve el error y puede reintentar. El encargado ve en Inventario qué ventas no descontaron. |

## 3. Reintento

1. Procesos incluidos: descuento por venta, devolución por anulación, activación y cancelación de membresía por venta, y alta de socio.
2. Hay hasta **5 reintentos**: a los 2 min, 10 min, 30 min, 2 h y 12 h. Después pasa a **Requiere atención**.
3. Un evento que quedó a medias porque el servidor se apagó cuenta como fallido a los 10 minutos.
4. Con varias instancias del backend, solo una reintenta a la vez.
5. La plataforma puede reintentar a mano. Ese intento no reinicia el contador.

## 4. Reglas de Inventario

1. **Una venta se aplica una sola vez.** El descuento y su constancia se guardan en la misma transacción. Si la constancia existe, repetir no hace nada.
2. **Conteo posterior.** Por producto y sucursal: si hay un conteo aplicado y creado después de la venta, o un ajuste manual posterior, ese producto no se descuenta y se anota. Los demás productos de la venta sí.
   - Cuenta la fecha en que se **creó** el conteo, no la de aplicación: es cuando se comparó con el sistema.
   - Vale también un conteo sin diferencias, que hoy no deja movimiento en el Kardex.
   - Contar un solo lote cubre el producto completo.
3. **Conteo en curso.** Si se descuenta una venta atrasada entre la creación y la aplicación de un conteo, este se rechaza y pide recalcularse. Sin esto se restaría dos veces.
4. **Anulación.** Solo devuelve lo que la venta descontó de verdad:
   - Descuento aplicado: devuelve como hoy, incluidos los productos que un conteo anterior a la anulación ya había restado. No se devuelve lo que se contó después de anular.
   - Descuento pendiente y el producto vuelve al stock: ambos se cierran sin movimientos.
   - Descuento pendiente y el producto se perdió: se registra la merma y el descuento sigue su propio reintento. El stock final es el mismo.
5. El movimiento lleva la fecha en que se registra e indica la fecha original de la venta. No se modifican días ya cerrados.

## 5. Reglas de Membresías

1. Una línea de venta activa el plan una sola vez, como hoy.
2. Si la venta ya se anuló, el plan no se activa.
3. Un plan recuperado empieza según `gym.recovered_subscription_start`, con el valor guardado al fallar por primera vez. Una activación sin fallas no cambia.
4. Con **fecha de pago**, un plan muy corto recuperado tarde puede quedar vencido al activarse.

## 6. Diseño técnico

- **`core.recovery`** (nuevo, hexagonal estricta):
  - `domain`: `RecoverableProcess` con sus estados `RETRYING`, `NEEDS_ATTENTION` y `RESOLVED`, y la política de espera.
  - `application`: registrar fallo, marcar resuelto, reintentar los vencidos y reintentar a mano.
  - `infrastructure`: tarea programada, JPA y adaptador de Spring Modulith.
  - `.api`: `ProcessRecovery` (ejecuta un oyente y registra su resultado) y `FailedProcessQueryApi`.
- **`modules.inventory.internal.orderstock`** (nuevo, hexagonal estricta): constancia por venta y regla del conteo posterior.
- **Stock insuficiente:** antes se perdía sin aviso; ahora también se registra y se reintenta.
- **Reenvío:** se usa el de Spring Modulith, filtrado por los identificadores vencidos. No se usa su lote por defecto: aplica el límite antes del filtro, y las fallas excluidas podrían bloquear a las demás.
- **Identificador fijo por oyente** (`@ApplicationModuleListener(id = …)`): renombrar una clase no pierde eventos, y las fallas antiguas quedan fuera porque tienen otro identificador.
- **Migración `V65`:**
  - `failed_processes`: empresa, sucursal, proceso, referencia, ticket, intentos, próximo intento, último error, regla vigente al fallar (`policy`) y estado. Única por empresa, referencia y proceso.
  - `order_stock_applications`: empresa, venta y operación. Única por esos tres datos.
  - `order_stock_application_lines`: resultado por producto (`APPLIED`, `COVERED_BY_COUNT`, `CANCELLED_BEFORE_APPLY`) y fecha del conteo.
- **Ventas anteriores a `V65`:** no tienen constancia. Para anularlas se usa el Kardex: si hay salida por esa venta, se devuelve.
- **API:** `GET /api/v1/backoffice/observability/failed-processes` y `POST …/{id}/retry` (plataforma, con auditoría); `GET /api/v1/inventory/pending-deductions?status=` (permiso de lectura de Inventario, solo sus sucursales).

## 7. Pantallas

Prototipos aprobados en Stitch `TectonERP`: "Inventario — Ventas sin descontar", su versión móvil "Cubiertas por un conteo" y "Backoffice — Procesos fallidos".

- **Backoffice → Observabilidad → Procesos fallidos:** empresa, proceso, ticket, intentos, último error y botón Reintentar.
- **ERP → Inventario → Kardex y Bajas → Ventas sin descontar** (subnivel, no opción del menú principal): ticket, fecha, productos, estado y, si aplica, la nota del conteo. Solo lectura y sin errores técnicos. El botón que la abre muestra cuántas requieren atención.

## 8. Pruebas mínimas

| Nivel | Casos |
|---|---|
| Dominio | Esperas y paso a Requiere atención; conteo anterior, posterior y en el mismo instante. |
| Integración | Falla y se recupera; repetir no duplica; apagado a medias; anulación con descuento pendiente; conteo sin diferencias; conteo en curso rechazado; venta anulada no activa plan; una falla antigua no se reintenta. |
| PostgreSQL | Dos instancias reintentando a la vez descuentan una sola vez. |
| Componentes | Ambas listas: vacía, con datos y sin permiso. |

## 9. Orden de construcción

1. Constancia por venta y anulación correcta. Resuelve por sí sola el stock inflado al anular.
2. Reintento automático de Inventario y Membresías.
3. Pantallas del Backoffice y del ERP.

Estado: terminado.

## 10. Casos no especificados

**Decidido (31/12/2026):** si un conteo ya había restado el producto y la venta se anula después, el producto vuelve al stock.

**Por decidir en el Sprint 12** (`TASK-1140`). No se implementan ahora. Se muestra lo que ocurre hoy.

| Caso | Qué ocurre hoy | Criticidad | Alternativas |
|---|---|---|---|
| Venta que aún no descontó, contada y luego anulada | La devolución no suma y el stock queda corto por esa cantidad | Baja: exige tres hechos seguidos | **Workaround (recomendado):** registrar la entrada como sobrante en Kardex y Bajas. Esperar al siguiente conteo. Sumarla automáticamente, en tarea propia |
| Plan muy corto recuperado tarde con fecha de pago | La membresía puede activarse ya vencida | Media: el socio pagó y no puede entrar | **Workaround (recomendado):** poner `gym.recovered_subscription_start` en fecha de recuperación. Dar cortesía o extender a mano. Avisar al recuperarla, en tarea propia |
