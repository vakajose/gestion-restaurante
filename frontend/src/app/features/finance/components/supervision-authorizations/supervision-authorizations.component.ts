import { Component, computed, input, output, signal } from '@angular/core';
import { ShiftAuthorizationDto, batchApproval } from '../../../../core/models/finance.models';
import { DigitalRefundSource } from '../../../../core/models/pos.models';
import {
  AuthorizationBatchSummaryComponent,
  AuthorizationQueueComponent,
  ModalComponent,
} from '../../../../shared/components/ui';

/** Las solicitudes de la sucursal, con las mismas tarjetas que Caja y aprobación en bloque. */
@Component({
  selector: 'app-supervision-authorizations',
  standalone: true,
  imports: [AuthorizationBatchSummaryComponent, AuthorizationQueueComponent, ModalComponent],
  host: { class: 'block' },
  template: `
    <div class="space-y-3" data-testid="tab-authorizations-content">
      <div class="flex justify-end">
        <button
          type="button"
          data-testid="btn-approve-all"
          [disabled]="submitting() || batch().approvable.length === 0"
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
      <app-authorization-batch-summary
        [authorizations]="batch().approvable"
        [excluded]="batch().excluded"
      ></app-authorization-batch-summary>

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
          Autorizar {{ batch().approvable.length }}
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
  readonly batch = computed(() => batchApproval(this.authorizations()));

  approveAll(): void {
    this.confirming.set(false);
    this.approveMany.emit(this.batch().approvable);
  }
}
