import { Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DrawerComponent } from '../drawer/drawer.component';
import { FormFieldComponent } from '../form-field/form-field.component';
import { OpenShiftChoice, ShiftCounterOptions } from '../../../../core/models/finance.models';

const DEFAULT_INITIAL_CASH = 200;

/**
 * Apertura de turno única para /pos y /cash-control (BUG-1107).
 * No pide menú: la lista de ventas pertenece a la Jornada del administrador.
 */
@Component({
  selector: 'app-open-shift-drawer',
  standalone: true,
  imports: [FormsModule, DrawerComponent, FormFieldComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="isOpen()"
      title="Abrir turno de caja"
      subtitle="Registra el efectivo con el que inicia la gaveta"
      [hasFooter]="true"
      (closed)="closed.emit()"
    >
      <div class="flex flex-col gap-4" data-testid="open-shift-drawer">
        <app-form-field
          label="Fondo inicial en gaveta (Bs.)"
          fieldId="open-shift-initial-cash"
          [required]="true"
          hint="Sirve de base para dar cambio durante el turno."
        >
          <input
            id="open-shift-initial-cash"
            data-testid="initial-cash-input"
            type="number"
            min="0"
            step="0.50"
            [ngModel]="initialCash()"
            (ngModelChange)="initialCash.set($event)"
            (keydown.enter)="submit()"
            class="w-full text-lg font-bold py-2.5 px-3 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none"
          />
        </app-form-field>

        <div class="flex flex-wrap gap-2" role="group" aria-label="Importes rápidos">
          @for (amount of quickAmounts; track amount) {
            <button
              type="button"
              [attr.data-testid]="'quick-cash-' + amount"
              (click)="initialCash.set(amount)"
              class="px-3 py-1.5 rounded-md border border-border bg-canvas text-xs font-semibold text-link hover:border-primary cursor-pointer"
            >
              Bs. {{ amount }}
            </button>
          }
        </div>

        @if (counters()?.selectable) {
          <div class="flex flex-col gap-1.5" data-testid="counter-selector">
            <p class="text-xs font-semibold text-link" id="open-shift-counter-label">Tu mostrador</p>
            <div class="flex flex-col gap-2" role="radiogroup" aria-labelledby="open-shift-counter-label">
              @for (counter of counters()!.counters; track counter.id) {
                <button
                  type="button"
                  role="radio"
                  [attr.data-testid]="'counter-option-' + counter.id"
                  [attr.aria-checked]="counter.id === selectedCounterId()"
                  [disabled]="counter.busy"
                  (click)="chosenCounterId.set(counter.id)"
                  [class]="counter.id === selectedCounterId()
                    ? 'flex items-center justify-between gap-2 px-3 py-2 rounded-md border border-primary bg-lightprimary/40 text-xs font-bold text-primary cursor-pointer'
                    : 'flex items-center justify-between gap-2 px-3 py-2 rounded-md border border-border bg-surface text-xs font-semibold text-link hover:border-primary disabled:opacity-60 disabled:cursor-not-allowed cursor-pointer'"
                >
                  <span>{{ counter.name }}</span>
                  @if (counter.busy) {
                    <span class="font-normal text-muted">Ocupado por {{ counter.busyBy ?? 'otro turno' }}</span>
                  }
                </button>
              }
            </div>
            @if (noFreeCounter()) {
              <p role="alert" class="text-xs text-warning font-semibold">
                No hay mostradores libres: espera a que se cierre un turno o pide al administrador que cree otro.
              </p>
            } @else {
              <p class="text-xs text-muted">Tus ventas descuentan de este mostrador.</p>
            }
          </div>
        }

        @if (sessionLabel()) {
          <div class="p-3 rounded-md bg-lightprimary/40 border border-primary/30 text-xs space-y-1" data-testid="preconfigured-session-info">
            <p class="font-bold text-primary">Jornada definida por Administración</p>
            <p class="text-link">Lista de ventas: <strong>{{ sessionLabel() }}</strong></p>
          </div>
        }

        @if (emptyCatalog()) {
          <div role="alert" class="p-3 rounded-md bg-lightwarning border border-warning/40 text-xs text-link" data-testid="empty-catalog-warning">
            <p class="font-bold text-warning">Catálogo sin ítems registrados</p>
            <p class="mt-1">Vas a abrir tu turno sin ningún ítem registrado. ¿Estás seguro?</p>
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
          data-testid="confirm-open-shift-btn"
          [disabled]="!canSubmit()"
          (click)="submit()"
          class="px-4 py-2 rounded-md text-xs font-bold bg-primary text-white hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
        >
          {{ submitLabel() }}
        </button>
      </div>
    </app-drawer>
  `,
})
export class OpenShiftDrawerComponent {
  readonly isOpen = input<boolean>(false);
  readonly isSubmitting = input<boolean>(false);
  readonly emptyCatalog = input<boolean>(false);
  readonly sessionLabel = input<string | null>(null);
  readonly counters = input<ShiftCounterOptions | null>(null);

  readonly closed = output<void>();
  readonly confirmed = output<OpenShiftChoice>();

  readonly quickAmounts = [100, 200, 300, 500];
  readonly initialCash = signal<number | null>(DEFAULT_INITIAL_CASH);
  private readonly emptyCatalogAcknowledged = signal<boolean>(false);

  readonly chosenCounterId = signal<string | null>(null);
  readonly selectedCounterId = computed(() => {
    const options = this.counters();
    return options?.selectable ? (this.chosenCounterId() ?? options.suggestedId) : null;
  });
  readonly noFreeCounter = computed(() => !!this.counters()?.selectable && !this.selectedCounterId());

  readonly canSubmit = computed(() => {
    const cash = this.initialCash();
    return !this.isSubmitting() && !this.noFreeCounter()
      && typeof cash === 'number' && Number.isFinite(cash) && cash >= 0;
  });

  readonly submitLabel = computed(() => {
    if (this.isSubmitting()) return 'Abriendo turno...';
    return this.emptyCatalog() && this.emptyCatalogAcknowledged() ? 'Sí, abrir turno igual' : 'Abrir turno';
  });

  constructor() {
    effect(() => {
      if (this.isOpen()) {
        untracked(() => {
          this.initialCash.set(DEFAULT_INITIAL_CASH);
          this.emptyCatalogAcknowledged.set(false);
          this.chosenCounterId.set(null);
        });
      }
    });
  }

  submit(): void {
    if (!this.canSubmit()) return;
    if (this.emptyCatalog() && !this.emptyCatalogAcknowledged()) {
      this.emptyCatalogAcknowledged.set(true);
      return;
    }
    this.confirmed.emit({ initialCash: this.initialCash() as number, counterId: this.selectedCounterId() });
  }
}
