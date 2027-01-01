import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { ShiftAuthorizationDto, formatAuthorizationTypeLabel } from '../../../../core/models/finance.models';

/** Lo que se va a autorizar en bloque: la lista, el total y lo que queda fuera. */
@Component({
  selector: 'app-authorization-batch-summary',
  standalone: true,
  imports: [DecimalPipe],
  host: { class: 'block' },
  template: `
    <div class="space-y-3 text-xs text-link">
      <ul class="divide-y divide-border rounded-md border border-border">
        @for (auth of authorizations(); track auth.id) {
          <li class="flex justify-between gap-3 p-2.5" data-testid="approve-all-item">
            <span class="min-w-0">
              <span class="font-semibold">{{ typeLabel(auth.requestType) }}</span>
              · {{ auth.requestedByName || 'Cajero' }}
              <span class="block text-bodytext truncate">{{ auth.justification }}</span>
            </span>
            <span class="font-mono whitespace-nowrap">Bs. {{ auth.amount || 0 | number: '1.2-2' }}</span>
          </li>
        }
      </ul>
      <p class="flex justify-between font-bold" data-testid="approve-all-total">
        <span>Total</span>
        <span class="font-mono">Bs. {{ total() | number: '1.2-2' }}</span>
      </p>
      @if (excluded(); as count) {
        <p class="p-2.5 rounded-md bg-lightwarning" data-testid="approve-all-excluded">
          Queda fuera {{ count }} {{ count === 1 ? 'devolución digital' : 'devoluciones digitales' }}: en cada una hay que elegir de dónde sale el dinero.
        </p>
      }
    </div>
  `,
})
export class AuthorizationBatchSummaryComponent {
  readonly authorizations = input.required<ShiftAuthorizationDto[]>();
  readonly excluded = input(0);
  readonly total = computed(() => this.authorizations().reduce((sum, a) => sum + Number(a.amount ?? 0), 0));
  readonly typeLabel = formatAuthorizationTypeLabel;
}
