import { Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CreateExpenseRequest, ExpenseType } from '../../../core/models/finance.models';
import { DrawerComponent, FormFieldComponent, PinKeypadComponent, isCompletePin } from '../../../shared/components/ui';

export type ExpenseDraft = Omit<CreateExpenseRequest, 'branchId' | 'cashShiftId' | 'expenseDate'>;

/** Registro de gasto de caja con autorización inmediata por PIN o solicitud al supervisor (BUG-1104). */
@Component({
  selector: 'app-expense-form-drawer',
  standalone: true,
  imports: [FormsModule, DrawerComponent, FormFieldComponent, PinKeypadComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="isOpen()"
      title="Registrar gasto de caja"
      subtitle="Egresos menores pagados durante el turno"
      [hasFooter]="true"
      [isDirty]="isDirty()"
      (closed)="closed.emit()"
    >
      <div class="flex flex-col gap-4">
        <app-form-field label="Descripción del gasto" fieldId="expense-desc" [required]="true">
          <input
            id="expense-desc"
            data-testid="input-expense-desc"
            type="text"
            [ngModel]="description()"
            (ngModelChange)="description.set($event)"
            placeholder="Ej: hielo, taxi, limpieza..."
            [class]="fieldClass"
          />
        </app-form-field>

        <div class="grid grid-cols-2 gap-4">
          <app-form-field label="Monto (Bs.)" fieldId="expense-amount" [required]="true">
            <input
              id="expense-amount"
              data-testid="input-expense-amount"
              type="number"
              step="0.50"
              min="0.50"
              [ngModel]="amount()"
              (ngModelChange)="amount.set($event)"
              [class]="fieldClass"
            />
          </app-form-field>
          <app-form-field label="Categoría" fieldId="expense-type" [required]="true">
            <select
              id="expense-type"
              data-testid="select-expense-type"
              [ngModel]="expenseType()"
              (ngModelChange)="expenseType.set($event)"
              [class]="fieldClass"
            >
              <option value="DAILY_OPERATIONAL">Operativo Diario</option>
              <option value="MONTHLY_FIXED_PRORATED">Fijo Mensual Prorrateado</option>
            </select>
          </app-form-field>
        </div>

        <label class="flex items-center gap-2 text-xs text-link cursor-pointer">
          <input
            type="checkbox"
            [ngModel]="paidFromDrawer()"
            (ngModelChange)="paidFromDrawer.set($event)"
            class="rounded text-primary focus:ring-primary"
          />
          Descontar el dinero de la gaveta física
        </label>

        <app-form-field label="Enlace del comprobante (opcional)" fieldId="expense-evidence">
          <input
            id="expense-evidence"
            type="text"
            [ngModel]="evidenceUrl()"
            (ngModelChange)="evidenceUrl.set($event)"
            placeholder="https://..."
            [class]="fieldClass"
          />
        </app-form-field>

        @if (requiresAuthorization()) {
          <div role="group" aria-labelledby="expense-auth-title" class="pt-4 border-t border-border flex flex-col gap-3">
            <p id="expense-auth-title" class="text-xs font-semibold uppercase tracking-wider text-link">Autorización del supervisor</p>
            <div class="grid grid-cols-2 gap-2">
              <button
                type="button"
                data-testid="expense-auth-remote"
                [attr.aria-pressed]="!authorizeNow()"
                (click)="authorizeNow.set(false)"
                [class]="optionClass(!authorizeNow())"
              >
                Enviar solicitud
              </button>
              <button
                type="button"
                data-testid="expense-auth-pin"
                [attr.aria-pressed]="authorizeNow()"
                (click)="authorizeNow.set(true)"
                [class]="optionClass(authorizeNow())"
              >
                Autorizar ahora con PIN
              </button>
            </div>
            @if (authorizeNow()) {
              <app-pin-keypad [(pin)]="pin"></app-pin-keypad>
            } @else {
              <p class="text-xs text-bodytext">
                Quedará pendiente hasta que un supervisor la resuelva. No podrás cerrar el turno con solicitudes pendientes.
              </p>
            }
          </div>
        }
      </div>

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
          data-testid="btn-submit-expense"
          [disabled]="!canSubmit()"
          (click)="submit()"
          class="px-4 py-2 rounded-md text-xs font-bold bg-primary text-white hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
        >
          {{ isSubmitting() ? 'Registrando...' : 'Registrar gasto' }}
        </button>
      </div>
    </app-drawer>
  `,
})
export class ExpenseFormDrawerComponent {
  readonly isOpen = input<boolean>(false);
  readonly isSubmitting = input<boolean>(false);
  readonly requiresAuthorization = input<boolean>(true);

  readonly closed = output<void>();
  readonly confirmed = output<ExpenseDraft>();

  readonly description = signal<string>('');
  readonly amount = signal<number | null>(null);
  readonly expenseType = signal<ExpenseType>('DAILY_OPERATIONAL');
  readonly paidFromDrawer = signal<boolean>(true);
  readonly evidenceUrl = signal<string>('');
  readonly authorizeNow = signal<boolean>(false);
  readonly pin = signal<string>('');

  readonly isDirty = computed(() => Boolean(this.description().trim() || this.amount() || this.evidenceUrl().trim()));
  readonly canSubmit = computed(
    () =>
      !this.isSubmitting() &&
      Boolean(this.description().trim()) &&
      (this.amount() ?? 0) > 0 &&
      (!this.usesPin() || isCompletePin(this.pin()))
  );
  private readonly usesPin = computed(() => this.requiresAuthorization() && this.authorizeNow());

  readonly fieldClass =
    'w-full text-sm py-2 px-3 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none';

  constructor() {
    effect(() => {
      if (this.isOpen()) untracked(() => this.reset());
    });
  }

  optionClass(active: boolean): string {
    const base = 'px-3 py-2 rounded-md border text-xs font-semibold cursor-pointer transition-colors';
    return active
      ? `${base} border-primary bg-lightprimary text-primary`
      : `${base} border-border bg-surface text-bodytext hover:border-primary`;
  }

  submit(): void {
    if (!this.canSubmit()) return;
    this.confirmed.emit({
      expenseType: this.expenseType(),
      description: this.description().trim(),
      amount: this.amount() as number,
      paidFromCashDrawer: this.paidFromDrawer(),
      evidenceUrl: this.evidenceUrl().trim() || undefined,
      supervisorPin: this.usesPin() ? this.pin() : undefined,
    });
  }

  private reset(): void {
    this.description.set('');
    this.amount.set(null);
    this.expenseType.set('DAILY_OPERATIONAL');
    this.paidFromDrawer.set(true);
    this.evidenceUrl.set('');
    this.authorizeNow.set(false);
    this.pin.set('');
  }
}
