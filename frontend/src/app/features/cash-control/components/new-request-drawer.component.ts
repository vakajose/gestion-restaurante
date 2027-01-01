import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExtractionSource } from '../../../core/models/counter.models';
import { CounterService } from '../../../core/services/counter.service';
import { ButtonComponent, DrawerComponent, FormFieldComponent } from '../../../shared/components/ui';

export interface ExtractionDraft {
  payload: { sourceWarehouseId: string; lines: { itemId: string; quantity: number }[] };
  justification: string;
}

/** Nueva solicitud: primero el tipo y después sus datos (especificación §5). */
@Component({
  selector: 'app-new-request-drawer',
  standalone: true,
  imports: [FormsModule, ButtonComponent, DrawerComponent, FormFieldComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      [isOpen]="isOpen()"
      [title]="step() === 'type' ? 'Nueva solicitud' : 'Extracción de almacén'"
      [subtitle]="step() === 'type' ? '¿Qué necesitas?' : 'Pasa productos del almacén al mostrador cuando se apruebe'"
      [hasFooter]="step() === 'extraction'"
      [isDirty]="lines().length > 0"
      (closed)="closed.emit()"
    >
      @if (step() === 'type') {
        <div class="flex flex-col gap-2">
          <button type="button" data-testid="request-expense" (click)="expense.emit()" [class]="optionClass">
            <span class="font-semibold">Gasto menor</span>
            <span class="text-xs text-bodytext">Dinero que sale de la caja</span>
          </button>
          <button type="button" data-testid="request-cancellation" (click)="cancellation.emit()" [class]="optionClass">
            <span class="font-semibold">Anulación de venta</span>
            <span class="text-xs text-bodytext">Se elige la venta en Ventas y Pedidos</span>
          </button>
          @if (hasCounter()) {
            <button type="button" data-testid="request-extraction" (click)="startExtraction()" [class]="optionClass">
              <span class="font-semibold">Extracción de almacén</span>
              <span class="text-xs text-bodytext">Reponer productos en el mostrador</span>
            </button>
          }
        </div>
      } @else {
        <div class="flex flex-col gap-4" data-testid="extraction-form">
          @if (loadFailed()) {
            <p role="alert" class="text-sm text-bodytext">No se pudo consultar el almacén.</p>
          } @else if (sources() === null) {
            <p class="text-sm text-bodytext">Consultando el almacén…</p>
          } @else if (!source()?.products?.length) {
            <p class="text-sm text-bodytext" data-testid="extraction-empty">El almacén no tiene productos para extraer.</p>
          } @else {
            @if (sources()!.length > 1) {
              <app-form-field label="Almacén" fieldId="extraction-source">
                <select
                  id="extraction-source"
                  data-testid="extraction-source"
                  [ngModel]="source()!.warehouseId"
                  (ngModelChange)="chooseSource($event)"
                  [class]="fieldClass"
                >
                  @for (option of sources(); track option.warehouseId) {
                    <option [ngValue]="option.warehouseId">{{ option.name }}</option>
                  }
                </select>
              </app-form-field>
            }
            <input
              type="search"
              aria-label="Buscar producto"
              placeholder="Buscar producto"
              [ngModel]="search()"
              (ngModelChange)="search.set($event)"
              [class]="fieldClass"
            />
            <ul class="divide-y divide-border rounded-md border border-border">
              @for (product of matching(); track product.itemId) {
                <li class="flex items-center justify-between gap-3 p-2.5">
                  <span class="min-w-0">
                    <span class="block text-sm font-semibold text-link break-words">{{ product.name }}</span>
                    <span class="text-xs text-bodytext">Hay {{ product.available }} {{ product.unit }}</span>
                  </span>
                  <input
                    type="number"
                    inputmode="decimal"
                    min="0"
                    step="any"
                    [max]="product.available"
                    [attr.data-testid]="'extraction-qty-' + product.code"
                    [attr.aria-label]="'Cantidad de ' + product.name"
                    [ngModel]="quantities()[product.itemId] ?? null"
                    (ngModelChange)="setQuantity(product.itemId, $event)"
                    class="w-24 shrink-0 text-base font-bold py-2 px-3 rounded-md bg-canvas text-link border focus:outline-none focus:ring-2 focus:ring-primary"
                    [class.border-error]="(quantities()[product.itemId] ?? 0) > product.available"
                    [class.border-border]="(quantities()[product.itemId] ?? 0) <= product.available"
                  />
                </li>
              }
            </ul>
            @if (exceeds()) {
              <p role="alert" class="text-xs text-error">No se puede pedir más de lo que hay en el almacén.</p>
            }
            <app-form-field label="Motivo (opcional)" fieldId="extraction-reason">
              <input
                id="extraction-reason"
                data-testid="extraction-reason"
                type="text"
                maxlength="255"
                [ngModel]="justification()"
                (ngModelChange)="justification.set($event)"
                [class]="fieldClass"
              />
            </app-form-field>
          }
        </div>
      }
      @if (step() === 'extraction') {
        <div drawerFooter class="flex items-center justify-end gap-2">
          <app-button variant="neutral" (btnClick)="step.set('type')">Volver</app-button>
          <app-button
            data-testid="btn-send-extraction"
            variant="primary"
            [loading]="isSubmitting()"
            [disabled]="lines().length === 0 || exceeds()"
            (btnClick)="send()"
          >
            Pedir extracción
          </app-button>
        </div>
      }
    </app-drawer>
  `,
})
export class NewRequestDrawerComponent {
  private readonly counterService = inject(CounterService);

  readonly isOpen = input.required<boolean>();
  readonly branchId = input<string | null>(null);
  readonly hasCounter = input(false);
  readonly isSubmitting = input(false);

  readonly closed = output<void>();
  readonly expense = output<void>();
  readonly cancellation = output<void>();
  readonly extraction = output<ExtractionDraft>();

  readonly optionClass =
    'flex flex-col items-start gap-0.5 p-3 rounded-md border border-border bg-surface text-sm text-link text-left hover:border-primary cursor-pointer';
  readonly fieldClass =
    'w-full text-sm py-2 px-3 rounded-md bg-canvas text-link border border-border focus:outline-none focus:ring-2 focus:ring-primary';

  readonly step = signal<'type' | 'extraction'>('type');
  readonly sources = signal<ExtractionSource[] | null>(null);
  readonly sourceId = signal<string | null>(null);
  readonly loadFailed = signal(false);
  readonly search = signal('');
  readonly quantities = signal<Record<string, number | null>>({});
  readonly justification = signal('');

  readonly source = computed(() => {
    const all = this.sources() ?? [];
    return all.find((s) => s.warehouseId === this.sourceId()) ?? all[0];
  });
  readonly matching = computed(() => {
    const term = this.search().trim().toLowerCase();
    return (this.source()?.products ?? []).filter((p) => `${p.name} ${p.code}`.toLowerCase().includes(term));
  });
  readonly lines = computed(() =>
    (this.source()?.products ?? [])
      .map((p) => ({ itemId: p.itemId, quantity: Number(this.quantities()[p.itemId] ?? 0), available: p.available }))
      .filter((line) => line.quantity > 0)
  );
  readonly exceeds = computed(() => this.lines().some((line) => line.quantity > line.available));

  constructor() {
    effect(() => {
      if (this.isOpen()) untracked(() => this.reset());
    });
  }

  startExtraction(): void {
    const branchId = this.branchId();
    if (!branchId) return;
    this.step.set('extraction');
    this.sources.set(null);
    this.loadFailed.set(false);
    this.counterService.extractionOptions(branchId).subscribe({
      next: (sources) => this.sources.set(sources),
      error: () => this.loadFailed.set(true),
    });
  }

  chooseSource(warehouseId: string): void {
    this.sourceId.set(warehouseId);
    this.quantities.set({});
  }

  setQuantity(itemId: string, quantity: number | null): void {
    this.quantities.update((all) => ({ ...all, [itemId]: quantity }));
  }

  send(): void {
    const source = this.source();
    if (!source || this.lines().length === 0 || this.exceeds()) return;
    this.extraction.emit({
      payload: {
        sourceWarehouseId: source.warehouseId,
        lines: this.lines().map(({ itemId, quantity }) => ({ itemId, quantity })),
      },
      justification: this.justification().trim(),
    });
  }

  private reset(): void {
    this.step.set('type');
    this.sources.set(null);
    this.sourceId.set(null);
    this.search.set('');
    this.quantities.set({});
    this.justification.set('');
  }
}
