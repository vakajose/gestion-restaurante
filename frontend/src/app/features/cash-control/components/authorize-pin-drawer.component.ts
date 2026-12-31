import { DecimalPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ShiftAuthorizationDto, digitalRefundTicket, formatAuthorizationTypeLabel } from '../../../core/models/finance.models';
import { DigitalRefundSource } from '../../../core/models/pos.models';
import {
  BadgeComponent,
  DrawerComponent,
  FormFieldComponent,
  PinKeypadComponent,
  RefundSourceChoiceComponent,
  isCompletePin,
} from '../../../shared/components/ui';

/** Autoriza en el acto cualquier solicitud pendiente con el PIN del supervisor (BUG-1104). */
@Component({
  selector: 'app-authorize-pin-drawer',
  standalone: true,
  imports: [
    DecimalPipe,
    DatePipe,
    FormsModule,
    BadgeComponent,
    DrawerComponent,
    FormFieldComponent,
    PinKeypadComponent,
    RefundSourceChoiceComponent,
  ],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="authorization() !== null"
      title="Autorizar con PIN"
      subtitle="El supervisor aprueba sin cerrar la sesión del cajero"
      [hasFooter]="true"
      (closed)="closed.emit()"
    >
      @if (authorization(); as auth) {
        <div class="flex flex-col gap-5" data-testid="authorize-pin-drawer">
          <div class="p-4 rounded-md bg-canvas border border-border space-y-2 text-xs">
            <div class="flex items-center justify-between gap-2">
              <app-badge color="warning" size="sm">{{ typeLabel(auth.requestType) }}</app-badge>
              @if (auth.amount) {
                <strong class="text-base text-link">Bs. {{ auth.amount | number: '1.2-2' }}</strong>
              }
            </div>
            <p class="text-link">{{ auth.justification || 'Sin justificación registrada' }}</p>
            <p class="text-bodytext">
              Solicitado por {{ auth.requestedByName || 'Cajero' }} · {{ auth.createdAt | date: 'dd/MM/yyyy HH:mm' }}
            </p>
          </div>

          @if (refundTicket() !== null) {
            <app-refund-source-choice [(source)]="refundSource" [ticketNumber]="refundTicket()!"></app-refund-source-choice>
          }

          <app-pin-keypad [(pin)]="pin"></app-pin-keypad>

          <app-form-field label="Nota (opcional)" fieldId="authorize-notes">
            <textarea
              id="authorize-notes"
              rows="2"
              maxlength="255"
              [ngModel]="notes()"
              (ngModelChange)="notes.set($event)"
              class="w-full text-sm py-2 px-3 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none"
            ></textarea>
          </app-form-field>
        </div>
      }

      <div drawerFooter class="flex items-center justify-end gap-2">
        <button
          type="button"
          (click)="closed.emit()"
          class="px-4 py-2 rounded-md text-xs font-semibold border border-border bg-surface text-link hover:border-primary cursor-pointer"
        >
          Cancelar
        </button>
        <button
          type="button"
          data-testid="btn-confirm-authorize-pin"
          [disabled]="!canSubmit()"
          (click)="submit()"
          class="px-4 py-2 rounded-md text-xs font-bold bg-primary text-white hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
        >
          {{ isSubmitting() ? 'Autorizando...' : 'Autorizar' }}
        </button>
      </div>
    </app-drawer>
  `,
})
export class AuthorizePinDrawerComponent {
  readonly authorization = input<ShiftAuthorizationDto | null>(null);
  readonly isSubmitting = input<boolean>(false);

  readonly closed = output<void>();
  readonly confirmed = output<{ pin: string; notes?: string; refundSource?: DigitalRefundSource }>();

  readonly pin = signal<string>('');
  readonly notes = signal<string>('');
  readonly refundSource = signal<DigitalRefundSource | null>(null);
  readonly refundTicket = computed(() => {
    const authorization = this.authorization();
    return authorization ? digitalRefundTicket(authorization) : null;
  });
  readonly canSubmit = computed(
    () =>
      !this.isSubmitting() &&
      isCompletePin(this.pin()) &&
      (this.refundTicket() === null || this.refundSource() !== null)
  );
  readonly typeLabel = formatAuthorizationTypeLabel;

  constructor() {
    effect(() => {
      this.authorization();
      untracked(() => {
        this.pin.set('');
        this.notes.set('');
        this.refundSource.set(null);
      });
    });
  }

  submit(): void {
    if (!this.canSubmit()) return;
    const source = this.refundTicket() === null ? null : this.refundSource();
    this.confirmed.emit({
      pin: this.pin(),
      notes: this.notes().trim() || undefined,
      ...(source ? { refundSource: source } : {}),
    });
  }
}
