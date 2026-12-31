import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { ShiftEventDto, formatShiftEventLabel } from '../../../../core/models/finance.models';

/** Historial de un turno: qué pasó, quién lo hizo, cuándo y por qué. Destaca las ventas que llegaron tarde. */
@Component({
  selector: 'app-shift-history',
  standalone: true,
  imports: [DatePipe],
  host: { class: 'block' },
  template: `
    <section class="space-y-2 text-xs text-link" data-testid="shift-history">
      <h3 class="font-bold uppercase tracking-wider text-[11px]">Historial del turno</h3>
      <ol class="space-y-2">
        @for (event of events(); track $index) {
          <li class="flex flex-wrap justify-between gap-x-3 gap-y-0.5">
            <span class="min-w-0 break-words">
              <strong [class.text-error]="event.type === 'LATE_SALE'">{{ label(event.type) }}</strong>
              @if (event.actorName) {
                · {{ event.actorName }}
              }
              @if (event.reason) {
                <span class="block text-bodytext">{{ event.reason }}</span>
              }
            </span>
            <span class="text-bodytext">{{ event.occurredAt | date: 'dd/MM/yyyy HH:mm' }}</span>
          </li>
        }
      </ol>
    </section>
  `,
})
export class ShiftHistoryComponent {
  readonly events = input.required<ShiftEventDto[]>();
  readonly label = formatShiftEventLabel;
}
