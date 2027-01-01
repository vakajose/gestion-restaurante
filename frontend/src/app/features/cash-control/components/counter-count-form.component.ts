import { Component, computed, input, linkedSignal, model, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CounterEntry, isCounted } from '../../../core/models/counter.models';
import { StackedCellDirective, StackedRowsDirective, TablePaginationComponent } from '../../../shared/components/ui';

/** Anotar cantidades del mostrador, producto por producto. */
@Component({
  selector: 'app-counter-count-form',
  standalone: true,
  imports: [FormsModule, StackedCellDirective, StackedRowsDirective, TablePaginationComponent],
  host: { class: 'block' },
  template: `
    <div class="flex flex-col gap-3">
      <div class="flex flex-wrap items-center justify-between gap-2 text-sm">
        <span data-testid="counter-progress" class="text-bodytext">Anotados {{ countedTotal() }} de {{ entries().length }}</span>
        <input
          type="search"
          data-testid="counter-search"
          aria-label="Buscar producto"
          placeholder="Buscar producto"
          [ngModel]="search()"
          (ngModelChange)="search.set($event)"
          class="text-sm py-2 px-3 rounded-md bg-canvas text-link border border-border focus:outline-none focus:ring-2 focus:ring-primary"
        />
      </div>

      @if (entries().length === 0) {
        <p class="py-6 text-center text-sm text-bodytext">No hay productos en el mostrador.</p>
      } @else {
        <div class="rounded-md border border-border bg-surface">
          <table appStackedRows class="w-full text-left text-sm border-collapse">
            <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext">
              <tr>
                <th class="py-2.5 px-3">Producto</th>
                <th class="py-2.5 px-3 w-40">Cantidad</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (entry of visible(); track entry.itemId) {
                <tr role="row">
                  <td appStackedCell="title" class="py-2.5 px-3">
                    <span class="block font-semibold text-link">{{ entry.name }}</span>
                    <span class="text-xs text-bodytext">{{ entry.code }} · {{ entry.unit }}</span>
                  </td>
                  <td appStackedCell="value" stackedLabel="Cantidad" class="py-2.5 px-3">
                    <input
                      type="number"
                      inputmode="decimal"
                      min="0"
                      step="any"
                      [attr.data-testid]="'counter-qty-' + entry.code"
                      [attr.aria-label]="'Cantidad de ' + entry.name"
                      [ngModel]="entry.quantity"
                      (ngModelChange)="patch(entry.itemId, { quantity: $event })"
                      class="w-full text-base font-bold py-2 px-3 rounded-md bg-canvas text-link border border-border focus:outline-none focus:ring-2 focus:ring-primary"
                    />
                    @if (requireZeroReason() && entry.quantity === 0) {
                      <input
                        type="text"
                        maxlength="255"
                        [attr.data-testid]="'counter-reason-' + entry.code"
                        [attr.aria-label]="'Por qué no hay ' + entry.name"
                        placeholder="¿Por qué no hay? (obligatorio)"
                        [ngModel]="entry.zeroReason"
                        (ngModelChange)="patch(entry.itemId, { zeroReason: $event })"
                        class="mt-2 w-full text-sm py-2 px-3 rounded-md bg-canvas text-link border border-warning focus:outline-none focus:ring-2 focus:ring-primary"
                      />
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
          <app-table-pagination
            [page]="page()"
            [pageSize]="pageSize()"
            [totalItems]="matching().length"
            itemLabel="productos"
            (pageChange)="page.set($event)"
            (pageSizeChange)="pageSize.set($event)"
          ></app-table-pagination>
        </div>
      }
    </div>
  `,
})
export class CounterCountFormComponent {
  readonly entries = model.required<CounterEntry[]>();
  readonly requireZeroReason = input<boolean>(true);

  readonly search = signal('');
  readonly pageSize = signal(10);
  readonly page = linkedSignal({ source: () => [this.search(), this.pageSize()], computation: () => 0 });

  readonly countedTotal = computed(
    () =>
      this.entries().filter((entry) =>
        this.requireZeroReason() ? isCounted(entry) : typeof entry.quantity === 'number' && entry.quantity >= 0
      ).length
  );
  readonly matching = computed(() => {
    const term = this.search().trim().toLowerCase();
    return term
      ? this.entries().filter((entry) => `${entry.name} ${entry.code}`.toLowerCase().includes(term))
      : this.entries();
  });
  readonly visible = computed(() => {
    const start = this.page() * this.pageSize();
    return this.matching().slice(start, start + this.pageSize());
  });

  patch(itemId: string, change: Partial<CounterEntry>): void {
    this.entries.update((entries) => entries.map((entry) => (entry.itemId === itemId ? { ...entry, ...change } : entry)));
  }
}
