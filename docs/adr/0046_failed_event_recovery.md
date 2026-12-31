---
title: "ADR-0046: Recuperación de Eventos Fallidos de Inventario y Membresías"
category: "adr"
adr_number: "0046"
status: "accepted"
date: "2026-12-31"
tags:
  - adr
  - inventory
  - subscriptions
  - outbox
  - sprint-11
---

# ADR-0046: Recuperación de Eventos Fallidos de Inventario y Membresías

- **Módulos afectados:** `core.recovery` (nuevo), `modules.inventory`, `modules.subscriptions`, `backoffice-frontend`, `frontend`
- **Relacionado con:** `TASK-1138`, `BUG-1111`, [ADR-0044](./0044_standardized_inventory_categories_lots_packaging_and_ledger.md)
- **Especificación:** [sprint_11_failed_event_recovery_design.md](../project/sprints/sprint_11_failed_event_recovery_design.md)

## Contexto
Spring Modulith guarda los eventos que fallan, pero el proyecto no los reintenta. Reintentarlos sin más puede descontar dos veces, porque Inventario no guarda qué ventas ya aplicó y un conteo físico posterior puede haber corregido el stock.

## Decisión
1. Reintentar solo Inventario y Membresías, con espera creciente y un máximo de 5 reintentos.
2. Guardar una constancia por venta y operación, en la misma transacción que mueve el stock.
3. No descontar un producto contado después de la venta; dejar nota.
4. No recuperar las fallas anteriores.
5. Una membresía recuperada empieza en la fecha de pago o de activación, según parámetro. El valor se guarda al fallar.
6. Mostrar lo no resuelto a la plataforma, con reintento, y al encargado, en solo lectura.

## Alternativas descartadas
- **Republicar al reiniciar:** depende de reinicios e incluye estadísticas, que se duplicarían.
- **Descontar dentro del cobro:** un problema de inventario impediría vender.
- **Buscar en el Kardex si la venta ya se aplicó:** no distingue una venta sin aplicar de una cubierta por un conteo.

## Consecuencias
- Anular una venta sin descuento deja de inflar el stock.
- Un conteo puede pedir recalcularse si entra una venta atrasada.
- Un descuento rechazado por stock insuficiente ya no se pierde: se reintenta y queda visible.
- Estadísticas y auditoría siguen sin reintento.
