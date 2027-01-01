import { DecimalPipe } from '@angular/common';
import { Component, computed, input, output, signal } from '@angular/core';
import {
  ReplenishmentLineDto,
  ReplenishmentPreviewDto,
} from '../../../../core/models/replenishment.models';
import {
  ButtonComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../../shared/components/ui';

interface CounterView {
  counterId: string;
  name: string;
  /** Con más productos que el límite se resume y solo se listan los que requieren atención. */
  summarized: boolean;
  rows: ReplenishmentLineDto[];
  total: number;
  products: number;
  units: number;
  insufficient: number;
}

/** Lo que se trasladará al abrir la jornada (ADR-0045 §4.5). */
@Component({
  selector: 'app-replenishment-plan',
  standalone: true,
  imports: [DecimalPipe, ButtonComponent, StackedCellDirective, StackedRowsDirective, TablePaginationComponent],
  host: { class: 'block space-y-4', 'data-testid': 'replenishment-plan' },
  template: `
    @for (counter of counters(); track counter.counterId) {
      <section class="space-y-3">
        <h4 class="font-bold text-link">{{ counter.name }}</h4>

        @if (counter.summarized) {
          <dl class="grid grid-cols-3 gap-2" data-testid="replenishment-summary">
            <div class="p-3 rounded-md bg-canvas border border-border">
              <dt class="text-bodytext">Productos</dt>
              <dd class="text-base font-bold text-link">{{ counter.products }}</dd>
            </div>
            <div class="p-3 rounded-md bg-canvas border border-border">
              <dt class="text-bodytext">Unidades</dt>
              <dd class="text-base font-bold text-link">{{ counter.units | number: '1.0-3' }}</dd>
            </div>
            <div class="p-3 rounded-md bg-canvas border border-border">
              <dt class="text-bodytext">Sin stock suficiente</dt>
              <dd class="text-base font-bold" [class]="counter.insufficient ? 'text-warning' : 'text-link'">{{ counter.insufficient }}</dd>
            </div>
          </dl>
          <div class="p-3 rounded-md border border-primary/30 bg-lightprimary/30 space-y-2">
            <p class="font-bold text-link">¿Necesitas cambiar cantidades?</p>
            <p class="text-bodytext">En Inventario puedes buscar y ajustar todo el mostrador. Luego vuelves aquí para abrir la jornada.</p>
            <app-button variant="neutral" size="sm" data-testid="replenishment-adjust" (btnClick)="adjust.emit(counter.counterId)">
              Ajustar en Inventario
            </app-button>
          </div>
          <h5 class="font-bold text-link">Requieren atención ({{ counter.insufficient }})</h5>
        }

        @if (counter.total > 0) {
          <div class="rounded-md border border-border overflow-hidden">
            <table appStackedRows class="w-full text-left text-xs text-link">
              <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext uppercase tracking-wider">
                <tr>
                  <th class="py-2 px-3">Producto</th>
                  <th class="py-2 px-2 text-right">{{ counter.summarized ? 'Pide' : 'Hay' }}</th>
                  <th class="py-2 px-2 text-right">{{ counter.summarized ? 'En almacén' : targetLabel() }}</th>
                  <th class="py-2 px-3 text-right">Se traslada</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-border">
                @for (line of counter.rows; track line.itemId) {
                  <tr role="row" data-testid="replenishment-row">
                    <td appStackedCell="title" class="py-2 px-3">
                      <span class="font-semibold">{{ line.name }}</span>
                      @if (line.insufficient && !counter.summarized) {
                        <span class="block text-[11px] text-warning font-semibold">Solo hay {{ line.available | number: '1.0-3' }} en almacén</span>
                      }
                    </td>
                    <td appStackedCell="value" [stackedLabel]="counter.summarized ? 'Pide' : 'Hay'" class="py-2 px-2 text-right">
                      {{ (counter.summarized ? needed(line) : line.onCounter) | number: '1.0-3' }}
                    </td>
                    <td appStackedCell="meta" class="py-2 px-2 text-right">
                      <span class="md:hidden text-bodytext">{{ counter.summarized ? 'En almacén' : targetLabel() }}: </span>
                      {{ (counter.summarized ? line.available : line.target) | number: '1.0-3' }}
                    </td>
                    <td appStackedCell="status" class="py-2 px-3 text-right font-bold">
                      <span class="md:hidden font-normal text-bodytext">Se traslada </span>{{ line.toMove | number: '1.0-3' }}
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <app-table-pagination
              testId="replenishment-pagination"
              itemLabel="productos"
              [page]="pageOf(counter.counterId)"
              [pageSize]="pageSize()"
              [totalItems]="counter.total"
              (pageChange)="goTo(counter.counterId, $event)"
              (pageSizeChange)="pageSize.set($event); pages.set({})"
            ></app-table-pagination>
          </div>
        }

        @if (!counter.summarized) {
          <div class="flex flex-wrap items-center justify-between gap-2">
            <span class="text-bodytext" data-testid="replenishment-totals">
              {{ counter.products }} {{ counter.products === 1 ? 'producto' : 'productos' }} · {{ counter.units | number: '1.0-3' }} unidades
            </span>
            <app-button variant="neutral" size="sm" data-testid="replenishment-adjust" (btnClick)="adjust.emit(counter.counterId)">
              Ajustar en Inventario
            </app-button>
          </div>
        }
      </section>
    }
  `,
})
export class ReplenishmentPlanComponent {
  readonly preview = input.required<ReplenishmentPreviewDto>();
  /** Mostrador que se quiere ajustar en Inventario. */
  readonly adjust = output<string>();

  readonly pageSize = signal(20);
  readonly pages = signal<Record<string, number>>({});
  readonly targetLabel = computed(() => (this.preview().mode === 'ALL_STOCK' ? 'Quedará' : 'Completar hasta'));

  readonly counters = computed<CounterView[]>(() =>
    this.preview().counters.map((counter) => {
      const summarized = counter.lines.length > this.preview().summaryThreshold;
      const listed = summarized ? counter.lines.filter((line) => line.insufficient) : counter.lines;
      const start = this.pageOf(counter.counterId) * this.pageSize();
      return {
        counterId: counter.counterId,
        name: counter.name,
        summarized,
        rows: listed.slice(start, start + this.pageSize()),
        total: listed.length,
        products: counter.lines.filter((line) => line.toMove > 0).length,
        units: counter.lines.reduce((sum, line) => sum + line.toMove, 0),
        insufficient: counter.lines.filter((line) => line.insufficient).length,
      };
    }),
  );

  pageOf(counterId: string): number {
    return this.pages()[counterId] ?? 0;
  }

  goTo(counterId: string, page: number): void {
    this.pages.update((pages) => ({ ...pages, [counterId]: page }));
  }

  needed(line: ReplenishmentLineDto): number {
    return Math.max(line.target - line.onCounter, 0);
  }
}
