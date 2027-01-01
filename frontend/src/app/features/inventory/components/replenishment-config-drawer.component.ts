import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { ReplenishmentConfigLineDto } from '../../../core/models/replenishment.models';
import { ReplenishmentService } from '../../../core/services/replenishment.service';
import {
  ButtonComponent,
  DrawerComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../shared/components/ui';

/** Configuración diaria de un mostrador: hasta cuánto completar cada producto (ADR-0045 §4.5). */
@Component({
  selector: 'app-replenishment-config-drawer',
  standalone: true,
  imports: [DecimalPipe, ButtonComponent, DrawerComponent, StackedCellDirective, StackedRowsDirective, TablePaginationComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      pageDrawer
      data-testid="replenishment-config-drawer"
      [title]="'Reposición diaria · ' + (counter()?.name ?? '')"
      subtitle="Hasta cuánto completar cada producto al abrir la jornada"
      width="lg"
      [isOpen]="!!counter()"
      [hasFooter]="true"
      (closed)="closed.emit()"
    >
      <div class="space-y-3 text-xs">
        @if (!saved()) {
          <p data-testid="replenishment-proposal-notice" class="p-3 rounded-md border border-warning/40 bg-lightwarning text-link">
            Es una propuesta con lo más vendido. Revísala y guárdala: mientras no se guarde, no se repone nada.
          </p>
        }
        <input
          type="search"
          class="form-control text-xs"
          placeholder="Buscar producto o código..."
          aria-label="Buscar producto"
          data-testid="replenishment-config-search"
          [value]="search()"
          (input)="searchFor($any($event.target).value)"
        />
        <div class="rounded-md border border-border overflow-hidden">
          <table appStackedRows class="w-full text-left text-xs text-link">
            <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext uppercase tracking-wider">
              <tr>
                <th class="py-2 px-3">Producto</th>
                <th class="py-2 px-2 text-right">Mostrador</th>
                <th class="py-2 px-2 text-right">Almacén</th>
                <th class="py-2 px-3 text-right">Completar hasta</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (line of pageLines(); track line.itemId) {
                <tr role="row">
                  <td appStackedCell="title" class="py-2 px-3">
                    <span class="font-semibold" data-testid="replenishment-config-name">{{ line.name }}</span>
                    <span class="block text-[11px] text-bodytext">{{ line.code }} · {{ line.unit }}</span>
                  </td>
                  <td appStackedCell="value" stackedLabel="Mostrador" class="py-2 px-2 text-right">{{ line.onCounter | number: '1.0-3' }}</td>
                  <td appStackedCell="status" class="py-2 px-2 text-right">
                    <span class="md:hidden text-bodytext">Almacén: </span>{{ line.inStorage | number: '1.0-3' }}
                  </td>
                  <td appStackedCell="action" class="py-2 px-3 text-right">
                    <input
                      type="number"
                      min="0"
                      step="any"
                      class="form-control text-xs w-24 ml-auto"
                      [attr.aria-label]="'Completar hasta, ' + line.name"
                      [attr.data-testid]="'replenishment-target-' + line.code"
                      [value]="targets()[line.itemId] ?? ''"
                      (input)="setTarget(line.itemId, $any($event.target).value)"
                    />
                  </td>
                </tr>
              }
            </tbody>
          </table>
          <app-table-pagination
            testId="replenishment-config-pagination"
            itemLabel="productos"
            [page]="page()"
            [pageSize]="pageSize()"
            [totalItems]="filtered().length"
            (pageChange)="page.set($event)"
            (pageSizeChange)="pageSize.set($event); page.set(0)"
          ></app-table-pagination>
        </div>
        @if (error(); as message) {
          <p role="alert" data-testid="replenishment-config-error" class="text-error font-semibold">{{ message }}</p>
        }
      </div>
      <div drawerFooter class="flex items-center justify-end gap-2">
        <app-button variant="neutral" size="sm" (btnClick)="closed.emit()">Cancelar</app-button>
        <app-button variant="primary" size="sm" data-testid="replenishment-save" [disabled]="!loaded()" [loading]="saving()" (btnClick)="save()">
          Guardar
        </app-button>
      </div>
    </app-drawer>
  `,
})
export class ReplenishmentConfigDrawerComponent {
  private readonly replenishment = inject(ReplenishmentService);

  readonly counter = input<{ id: string; name: string } | null>(null);
  readonly closed = output<void>();
  readonly stored = output<void>();

  readonly lines = signal<ReplenishmentConfigLineDto[]>([]);
  readonly targets = signal<Record<string, string>>({});
  readonly saved = signal(true);
  readonly loaded = signal(false);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);

  readonly search = signal('');
  readonly page = signal(0);
  readonly pageSize = signal(10);
  readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    return term ? this.lines().filter((l) => `${l.name} ${l.code}`.toLowerCase().includes(term)) : this.lines();
  });
  readonly pageLines = computed(() => {
    const start = this.page() * this.pageSize();
    return this.filtered().slice(start, start + this.pageSize());
  });

  constructor() {
    effect(() => {
      const counter = this.counter();
      untracked(() => this.load(counter?.id));
    });
  }

  searchFor(term: string): void {
    this.search.set(term);
    this.page.set(0);
  }

  setTarget(itemId: string, value: string): void {
    this.targets.update((targets) => ({ ...targets, [itemId]: value }));
  }

  save(): void {
    const counter = this.counter();
    if (!counter || this.saving()) return;
    const lines = Object.entries(this.targets())
      .map(([itemId, value]) => ({ itemId, target: Number(value) }))
      .filter((line) => line.target > 0);
    this.saving.set(true);
    this.error.set(null);
    this.replenishment.saveConfig(counter.id, lines).subscribe({
      next: () => {
        this.saving.set(false);
        this.stored.emit();
        this.closed.emit();
      },
      error: (error: HttpErrorResponse) => {
        this.saving.set(false);
        this.error.set(error.error?.detail ?? 'No se pudo guardar.');
      },
    });
  }

  private load(counterId: string | undefined): void {
    this.lines.set([]);
    this.targets.set({});
    this.loaded.set(false);
    this.saved.set(true);
    this.error.set(null);
    this.searchFor('');
    if (!counterId) return;
    this.replenishment.config(counterId).subscribe({
      next: (config) => {
        this.saved.set(config.saved);
        // Lo configurado primero; el orden no cambia mientras se edita.
        this.lines.set([...config.lines].sort((a, b) => Number(b.target !== null) - Number(a.target !== null)));
        this.targets.set(
          Object.fromEntries(config.lines.filter((l) => l.target !== null).map((l) => [l.itemId, String(l.target)])),
        );
        this.loaded.set(true);
      },
      error: () => this.error.set('No se pudo cargar la configuración.'),
    });
  }
}
