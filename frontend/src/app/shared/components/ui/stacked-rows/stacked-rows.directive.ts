import { Directive, input } from '@angular/core';

/** Zona que ocupa la celda cuando la fila se apila en pantallas pequeñas. */
export type StackedCellSlot = 'title' | 'status' | 'meta' | 'value' | 'action';

/**
 * Convierte una tabla en filas apiladas por debajo de `md` (768px), sin duplicar el
 * marcado: el aspecto está en `.stacked-rows` (`styles.css`). Los roles explícitos
 * conservan la tabla para lectores de pantalla al cambiar `display`; cada `<tr>` del
 * cuerpo lleva `role="row"` en la plantilla.
 */
@Directive({
  selector: 'table[appStackedRows]',
  standalone: true,
  host: { class: 'stacked-rows', role: 'table' },
})
export class StackedRowsDirective {}

@Directive({
  selector: 'td[appStackedCell]',
  standalone: true,
  host: {
    role: 'cell',
    '[attr.data-stacked-cell]': 'appStackedCell()',
    '[attr.data-stacked-label]': 'stackedLabel()',
  },
})
export class StackedCellDirective {
  readonly appStackedCell = input.required<StackedCellSlot>();
  /** Nombre de la columna, visible solo en móvil porque allí se oculta la cabecera. */
  readonly stackedLabel = input<string | null>(null);
}
