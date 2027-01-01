import { Component, effect, input, output, signal, untracked } from '@angular/core';
import { ShiftAuthorizationDto } from '../../../core/models/finance.models';
import {
  AuthorizationBatchSummaryComponent,
  DrawerComponent,
  PinKeypadComponent,
  isCompletePin,
} from '../../../shared/components/ui';

/** Autoriza de una vez todo lo pendiente con un solo PIN de supervisor (ADR-0045 §5). */
@Component({
  selector: 'app-authorize-all-pin-drawer',
  standalone: true,
  imports: [AuthorizationBatchSummaryComponent, DrawerComponent, PinKeypadComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="authorizations() !== null"
      title="Autorizar todas"
      subtitle="El supervisor aprueba con un solo PIN"
      [hasFooter]="true"
      (closed)="closed.emit()"
    >
      @if (authorizations(); as pending) {
        <div class="flex flex-col gap-5" data-testid="authorize-all-pin-drawer">
          <app-authorization-batch-summary [authorizations]="pending" [excluded]="excluded()"></app-authorization-batch-summary>
          <app-pin-keypad [(pin)]="pin"></app-pin-keypad>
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
          data-testid="btn-confirm-authorize-all"
          [disabled]="!canSubmit()"
          (click)="confirmed.emit(pin())"
          class="px-4 py-2 rounded-md text-xs font-bold bg-primary text-white hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
        >
          {{ isSubmitting() ? 'Autorizando...' : 'Autorizar ' + (authorizations()?.length ?? 0) }}
        </button>
      </div>
    </app-drawer>
  `,
})
export class AuthorizeAllPinDrawerComponent {
  readonly authorizations = input<ShiftAuthorizationDto[] | null>(null);
  readonly excluded = input(0);
  readonly isSubmitting = input(false);

  readonly closed = output<void>();
  readonly confirmed = output<string>();

  readonly pin = signal('');

  constructor() {
    effect(() => {
      this.authorizations();
      untracked(() => this.pin.set(''));
    });
  }

  canSubmit(): boolean {
    return !this.isSubmitting() && isCompletePin(this.pin());
  }
}
