import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';

/** Resultado de un cuadre de caja como se nombra en Supervisión: falta, sobra o cuadrado. */
@Component({
  selector: 'app-shift-cash-difference',
  standalone: true,
  imports: [DecimalPipe],
  template: `
    @if (difference() === null || difference() === undefined) {
      <span class="text-bodytext">—</span>
    } @else if (amount() < 0) {
      <span class="font-semibold text-error whitespace-nowrap">Faltan Bs. {{ -amount() | number: '1.2-2' }}</span>
    } @else if (amount() > 0) {
      <span class="font-semibold text-success whitespace-nowrap">Sobran Bs. {{ amount() | number: '1.2-2' }}</span>
    } @else {
      <span class="font-semibold text-success">Cuadrado</span>
    }
  `,
})
export class ShiftCashDifferenceComponent {
  readonly difference = input<number | null | undefined>();
  readonly amount = computed(() => this.difference() ?? 0);
}
