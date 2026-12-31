import { DecimalPipe } from '@angular/common';
import { Component, computed, input, output, signal } from '@angular/core';
import {
  ShiftAuthorizationDto,
  digitalRefundTicket,
  formatAuthorizationTypeLabel,
} from '../../../../core/models/finance.models';
import { DigitalRefundSource } from '../../../../core/models/pos.models';
import { AuthorizationQueueComponent, ModalComponent } from '../../../../shared/components/ui';

/** Las solicitudes de la sucursal, con las mismas tarjetas que Caja y aprobación en bloque. */
@Component({
  selector: 'app-supervision-authorizations',
  standalone: true,
  imports: [DecimalPipe, AuthorizationQueueComponent, ModalComponent],
  host: { class: 'block' },
  template: `
    <div class="space-y-3" data-testid="tab-authorizations-content">
      <div class="flex justify-end">
        <button
          type="button"
          data-testid="btn-approve-all"
          [disabled]="submitting() || approvable().length === 0"
          (click)="confirming.set(true)"
          class="px-4 py-2 rounded-md text-xs font-bold bg-primary text-white hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
        >
          Autorizar todas
        </button>
      </div>

      <app-authorization-queue
        [authorizations]="authorizations()"
        viewMode="SUPERVISOR"
        (approve)="approve.emit($event)"
        (reject)="reject.emit($event)"
      ></app-authorization-queue>
    </div>

    <app-modal
      [isOpen]="confirming()"
      title="Autorizar todas"
      [hasCustomFooter]="true"
      (closeModal)="confirming.set(false)"
    >
      <div class="space-y-3 text-xs text-link">
        <ul class="divide-y divide-border rounded-md border border-border">
          @for (auth of approvable(); track auth.id) {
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

      <div modalFooter class="flex justify-end gap-2 w-full">
        <button
          type="button"
          (click)="confirming.set(false)"
          class="px-4 py-2 rounded-md text-xs font-semibold border border-border bg-surface text-link cursor-pointer"
        >
          Cancelar
        </button>
        <button
          type="button"
          data-testid="btn-confirm-approve-all"
          (click)="approveAll()"
          class="px-4 py-2 rounded-md text-xs font-bold bg-primary text-white hover:bg-primaryemphasis cursor-pointer"
        >
          Autorizar {{ approvable().length }}
        </button>
      </div>
    </app-modal>
  `,
})
export class SupervisionAuthorizationsComponent {
  readonly authorizations = input.required<ShiftAuthorizationDto[]>();
  readonly submitting = input(false);

  readonly approve = output<{ id: string; notes?: string; refundSource?: DigitalRefundSource }>();
  readonly reject = output<{ id: string; reason: string }>();
  readonly approveMany = output<ShiftAuthorizationDto[]>();

  readonly confirming = signal(false);
  readonly typeLabel = formatAuthorizationTypeLabel;

  private readonly pending = computed(() => this.authorizations().filter((a) => a.status === 'PENDING'));
  readonly approvable = computed(() => this.pending().filter((a) => digitalRefundTicket(a) === null));
  readonly excluded = computed(() => this.pending().length - this.approvable().length);
  readonly total = computed(() => this.approvable().reduce((sum, a) => sum + Number(a.amount ?? 0), 0));

  approveAll(): void {
    this.confirming.set(false);
    this.approveMany.emit(this.approvable());
  }
}
