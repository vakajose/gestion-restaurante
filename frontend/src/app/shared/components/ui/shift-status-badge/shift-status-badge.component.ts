import { Component, computed, input } from '@angular/core';
import { ShiftStatus, formatShiftStatusLabel } from '../../../../core/models/finance.models';
import { BadgeComponent, UiBadgeColor, UiBadgeSize } from '../badge/badge.component';

const STATUS_COLORS: Record<ShiftStatus, UiBadgeColor> = {
  OPEN: 'success',
  CLOSING: 'warning',
  IN_REVIEW: 'info',
  RETURNED: 'error',
  CONSOLIDATED: 'neutral',
};

/** Estado de un turno de caja con el mismo nombre y color en toda la aplicación. */
@Component({
  selector: 'app-shift-status-badge',
  standalone: true,
  imports: [BadgeComponent],
  template: `<app-badge data-testid="shift-status-badge" [color]="color()" [pill]="true" [size]="size()">{{ label() }}</app-badge>`,
})
export class ShiftStatusBadgeComponent {
  readonly status = input.required<ShiftStatus>();
  readonly size = input<UiBadgeSize>('sm');

  readonly color = computed(() => STATUS_COLORS[this.status()] ?? 'neutral');
  readonly label = computed(() => formatShiftStatusLabel(this.status()));
}
