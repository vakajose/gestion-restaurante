import { formatDate, formatNumber } from '@angular/common';
import { Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ShiftAuthorizationDto } from '../../../core/models/finance.models';
import {
  CANCELLATION_REASON_LABELS,
  CancellationPolicyType,
  CancellationReason,
  DigitalRefundSource,
  OrderDto,
  RefundMethod,
} from '../../../core/models/pos.models';
import { DrawerComponent, FormFieldComponent, RefundSourceChoiceComponent } from '../../../shared/components/ui';

export interface CancellationDraft {
  reason: CancellationReason;
  notes?: string;
  refundMethod: RefundMethod;
  wasPrepared: boolean;
  stockDisposition: 'RESTOCK' | 'WASTE';
  refundSource?: DigitalRefundSource;
}

const PAYMENT_LABELS: Record<string, string> = {
  CASH: 'pagada en efectivo',
  QR: 'pagada en digital',
  CARD: 'pagada en digital',
  TRANSFER: 'pagada en digital',
  DIGITAL: 'pagada en digital',
  MIXED: 'pagada con varios medios',
};

/** Anulación de una venta: se solicita, o se ejecuta si ya está autorizada o quien anula se autoriza solo. */
@Component({
  selector: 'app-cancel-sale-drawer',
  standalone: true,
  imports: [FormsModule, DrawerComponent, FormFieldComponent, RefundSourceChoiceComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="order() !== null"
      [title]="'Anular venta #' + (order()?.ticketNumber ?? '')"
      [subtitle]="summary()"
      [hasFooter]="true"
      (closed)="closed.emit()"
    >
      @if (order()) {
        <div class="flex flex-col gap-5" data-testid="cancel-sale-drawer">
          @if (!hasOpenShift()) {
            <p role="status" data-testid="cancel-needs-shift" class="p-3 rounded-md bg-lightwarning border border-warning/40 text-xs text-link">
              Abre un turno de caja para registrar la devolución.
            </p>
          }

          <app-form-field label="Motivo de la anulación" fieldId="cancel-reason">
            <select
              id="cancel-reason"
              data-testid="select-cancellation-reason"
              [ngModel]="reason()"
              (ngModelChange)="reason.set($event)"
              [disabled]="locked()"
              [class]="fieldClass"
            >
              @for (option of reasons; track option.value) {
                <option [value]="option.value">{{ option.label }}</option>
              }
            </select>
          </app-form-field>

          <fieldset class="space-y-2">
            <legend class="text-xs font-bold text-link mb-2">¿Cómo se devuelve el dinero?</legend>
            <label [class]="card(refundMethod() === 'CASH')">
              <input type="radio" name="refund-method" data-testid="refund-method-cash"
                [checked]="refundMethod() === 'CASH'" [disabled]="locked()" (change)="refundMethod.set('CASH')" />
              <span>
                <strong class="block">Efectivo</strong>
                <span class="text-bodytext">Sale de la caja del turno abierto y resta del efectivo esperado</span>
              </span>
            </label>
            <label [class]="card(refundMethod() === 'DIGITAL')">
              <input type="radio" name="refund-method" data-testid="refund-method-digital"
                [checked]="refundMethod() === 'DIGITAL'" [disabled]="locked()" (change)="refundMethod.set('DIGITAL')" />
              <span>
                <strong class="block">Digital</strong>
                <span class="text-bodytext">Quien autoriza decide de dónde sale el dinero</span>
              </span>
            </label>
          </fieldset>

          @if (asksSource()) {
            <app-refund-source-choice [(source)]="refundSource"></app-refund-source-choice>
          }

          @switch (policy()) {
            @case ('NO_PHYSICAL_IMPACT') {
              <p class="text-xs text-bodytext" data-testid="cancellation-no-stock-box">
                Anulación de un servicio o plan: no mueve inventario.
              </p>
            }
            @case ('RESTOCK_OR_DAMAGE') {
              <fieldset class="space-y-2" data-testid="cancellation-restock-policy-box">
                <legend class="text-xs font-bold text-link mb-2">¿Qué pasa con los productos?</legend>
                <label [class]="card(!damaged())">
                  <input type="radio" name="products" data-testid="products-restock" [checked]="!damaged()"
                    [disabled]="locked()" (change)="damaged.set(false)" />
                  <strong>Regresan al inventario</strong>
                </label>
                <label [class]="card(damaged())">
                  <input type="radio" name="products" data-testid="products-damaged" [checked]="damaged()"
                    [disabled]="locked()" (change)="damaged.set(true)" />
                  <strong>Se dan de baja por daño</strong>
                </label>
              </fieldset>
            }
            @default {
              <fieldset class="space-y-2" data-testid="cancellation-prepared-box">
                <legend class="text-xs font-bold text-link mb-2">¿Qué pasa con los productos?</legend>
                <label [class]="card(!damaged())">
                  <input type="radio" name="products" data-testid="products-restock" [checked]="!damaged()"
                    [disabled]="locked()" (change)="damaged.set(false)" />
                  <strong>No se prepararon: regresan al inventario</strong>
                </label>
                <label [class]="card(damaged())">
                  <input type="radio" name="products" data-testid="products-damaged" [checked]="damaged()"
                    [disabled]="locked()" (change)="damaged.set(true)" />
                  <strong>Ya se prepararon o entregaron</strong>
                </label>
              </fieldset>
            }
          }

          <app-form-field label="Nota (opcional)" fieldId="cancel-notes">
            <textarea id="cancel-notes" rows="2" maxlength="255" data-testid="input-cancellation-notes"
              [ngModel]="notes()" (ngModelChange)="notes.set($event)" [class]="fieldClass"></textarea>
          </app-form-field>

          <p class="p-3 rounded-md bg-canvas border border-border text-xs text-bodytext" data-testid="cancel-authorization-notice">
            {{ notice() }}
          </p>
        </div>
      }

      <div drawerFooter class="flex items-center justify-end gap-2">
        <button type="button" (click)="closed.emit()"
          class="px-4 py-2 rounded-md text-xs font-semibold border border-border bg-surface text-link hover:border-primary cursor-pointer">
          Cancelar
        </button>
        <button type="button" data-testid="btn-submit-cancellation" [disabled]="!canSubmit()" (click)="submit()"
          class="px-4 py-2 rounded-md text-xs font-bold bg-primary text-white hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer">
          {{ executes() ? 'Anular venta' : 'Solicitar anulación' }}
        </button>
      </div>
    </app-drawer>
  `,
})
export class CancelSaleDrawerComponent {
  readonly order = input<OrderDto | null>(null);
  readonly policy = input<CancellationPolicyType>('KITCHEN_PREP_CHECK');
  /** Anulación que un supervisor ya aprobó: conserva lo aprobado y solo falta ejecutarla. */
  readonly approved = input<ShiftAuthorizationDto | null>(null);
  /** Quien anula tiene autorización automática. */
  readonly selfAuthorizes = input<boolean>(false);
  readonly hasOpenShift = input<boolean>(true);
  readonly isSubmitting = input<boolean>(false);

  readonly closed = output<void>();
  readonly confirmed = output<CancellationDraft>();

  readonly reason = signal<CancellationReason>('CUSTOMER_RETRACTED');
  readonly refundMethod = signal<RefundMethod>('CASH');
  readonly damaged = signal<boolean>(false);
  readonly notes = signal<string>('');
  readonly refundSource = signal<DigitalRefundSource | null>(null);

  readonly reasons = Object.entries(CANCELLATION_REASON_LABELS).map(([value, label]) => ({ value, label }));
  readonly fieldClass =
    'w-full text-sm py-2 px-3 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none';

  /** Lo aprobado no se cambia; una autorización sin detalle deja elegir. */
  readonly locked = computed(() => !!this.approved()?.payload);
  readonly executes = computed(() => this.approved() !== null || this.selfAuthorizes());
  readonly asksSource = computed(
    () => this.approved() === null && this.selfAuthorizes() && this.refundMethod() === 'DIGITAL'
  );
  readonly canSubmit = computed(
    () => !this.isSubmitting() && this.hasOpenShift() && (!this.asksSource() || this.refundSource() !== null)
  );
  readonly notice = computed(() => {
    if (this.approved()) return 'Un supervisor ya autorizó esta anulación.';
    if (this.selfAuthorizes()) return 'Tu autorización es automática: la venta se anula al confirmar.';
    return 'La anulación necesita la autorización de un supervisor. La venta no cambia hasta que se apruebe.';
  });
  readonly summary = computed(() => {
    const order = this.order();
    if (!order) return '';
    const when = order.createdAt ? `${formatDate(order.createdAt, 'dd/MM/yyyy · HH:mm', 'en-US')} · ` : '';
    const paid = PAYMENT_LABELS[order.paymentMethod?.toUpperCase() ?? ''] ?? '';
    return `${when}Bs. ${formatNumber(order.totalAmount, 'en-US', '1.2-2')}${paid ? ` · ${paid}` : ''}`;
  });

  constructor() {
    effect(() => {
      const order = this.order();
      const payload = this.approved()?.payload;
      untracked(() => this.reset(order, payload));
    });
  }

  card(selected: boolean): string {
    return `flex items-start gap-3 p-3 rounded-md border text-xs text-link cursor-pointer ${
      selected ? 'border-primary bg-lightprimary' : 'border-border bg-surface'
    }`;
  }

  submit(): void {
    if (!this.canSubmit()) return;
    const notes = this.notes().trim();
    const source = this.asksSource() ? this.refundSource() : null;
    this.confirmed.emit({
      reason: this.reason(),
      ...(notes ? { notes } : {}),
      refundMethod: this.refundMethod(),
      wasPrepared: this.policy() === 'KITCHEN_PREP_CHECK' && this.damaged(),
      stockDisposition: this.policy() === 'RESTOCK_OR_DAMAGE' && this.damaged() ? 'WASTE' : 'RESTOCK',
      ...(source ? { refundSource: source } : {}),
    });
  }

  private reset(order: OrderDto | null, approved?: Record<string, unknown> | null): void {
    const paidInCash = order?.paymentMethod?.toUpperCase() === 'CASH';
    this.reason.set((approved?.['reason'] as CancellationReason) ?? 'CUSTOMER_RETRACTED');
    this.refundMethod.set((approved?.['refundMethod'] as RefundMethod) ?? (paidInCash ? 'CASH' : 'DIGITAL'));
    this.damaged.set(approved?.['stockDisposition'] === 'WASTE' || approved?.['wasPrepared'] === true);
    this.notes.set((approved?.['notes'] as string) ?? '');
    this.refundSource.set(null);
  }
}
