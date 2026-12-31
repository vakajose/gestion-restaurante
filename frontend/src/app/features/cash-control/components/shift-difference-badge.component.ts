import { DecimalPipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { BadgeComponent } from '../../../shared/components/ui';

@Component({
  selector: 'app-shift-difference-badge',
  standalone: true,
  imports: [DecimalPipe, BadgeComponent],
  template: `
    @if ((difference() ?? 0) > 0) {
      <app-badge color="success" size="sm">+Bs. {{ difference() | number: '1.2-2' }} (Sobrante)</app-badge>
    } @else if ((difference() ?? 0) < 0) {
      <app-badge color="error" size="sm">Bs. {{ difference() | number: '1.2-2' }} (Faltante)</app-badge>
    } @else {
      <app-badge color="neutral" size="sm">Bs. 0.00 (Cuadrado)</app-badge>
    }
  `,
})
export class ShiftDifferenceBadgeComponent {
  readonly difference = input<number | null | undefined>(0);
}
