---
title: "ADR-0045: Cuadre de Turno por Caja y Mostrador, Almacenes y Consolidación Única"
category: "adr"
adr_number: "0045"
status: "accepted"
date: "2026-12-31"
tags:
  - adr
  - finance
  - inventory
  - cash-shift
  - warehouses
  - hexagonal
  - sprint-11
---

# ADR-0045: Cuadre de Turno por Caja y Mostrador, Almacenes y Consolidación Única

- **Módulos afectados:** `modules.finance`, `modules.inventory`, `modules.pos`, `modules.catalog`, `core.security`, `modules.company`, `frontend`, `backoffice-frontend`
- **Relacionado con:** `PB-122`, `TASK-1134`, [ADR-0005](./0005_cash_shift_expense_workflow.md), [ADR-0006](./0006_datetime_and_timezone_handling.md), [ADR-0044](./0044_standardized_inventory_categories_lots_packaging_and_ledger.md)
- **Especificación:** [sprint_11_shift_and_counter_reconciliation_design.md](../project/sprints/sprint_11_shift_and_counter_reconciliation_design.md)

## Contexto
El turno solo cuadraba dinero, sus estados no distinguían un cierre a medias de uno terminado, y ventas o devoluciones tardías podían alterar turnos ya certificados. Los clientes necesitan además controlar el producto que recibe y entrega cada cajero, sin imponerlo a quien no usa Inventario.

## Decisión
1. Un turno tiene un cuadre de caja y, si aplica, uno de mostrador. Se devuelven por separado y se consolidan juntos.
2. Estados del turno: `OPEN`, `CLOSING`, `IN_REVIEW`, `RETURNED` y `CONSOLIDATED`.
3. Los almacenes pertenecen a Inventario. Caja define un puerto para el cuadre de mostrador e Inventario lo implementa; Caja nunca depende de Inventario.
4. El conteo es ciego y ajusta el stock por diferencia al consolidar.
5. Un turno consolidado es inmutable: las ventas tardías quedan como incidencia y las devoluciones se registran en el turno abierto o fuera de los turnos.
6. Sin productos vinculados a Inventario no hay mostrador, almacenes ni límites.
7. Turnos, jornadas y autorizaciones migran a arquitectura hexagonal antes de recibir las reglas nuevas.

## Alternativas descartadas
- **Consolidaciones separadas para caja y mostrador:** permitía turnos a medio aprobar.
- **Mostrador asignado a la persona:** el stock pertenece al puesto, no a quien lo atiende.
- **Reemplazar el stock por lo contado:** borraría ventas del turno siguiente.
- **Añadir los estados al servicio actual:** mezclaba dos estilos en un servicio de unas 1.000 líneas.

## Consecuencias
- Las reglas de dinero y stock se prueban sin base de datos.
- `branch_stock` pasa a ser único por almacén, lo que obliga a revisar todas sus consultas.
- La migración precede a las funciones nuevas y debe conservar el comportamiento actual.
