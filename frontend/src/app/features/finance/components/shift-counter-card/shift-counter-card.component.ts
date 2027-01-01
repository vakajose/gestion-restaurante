import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, linkedSignal, signal, untracked } from '@angular/core';
import { CounterCountDto } from '../../../../core/models/counter.models';
import { CashShiftDto } from '../../../../core/models/finance.models';
import { CounterService } from '../../../../core/services/counter.service';
import {
  ExtractionListComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../../shared/components/ui';
import { counterSummary } from '../../shift-summary.utils';

/** Cuadre de mostrador de un turno (especificación §6.3). */
@Component({
  selector: 'app-shift-counter-card',
  standalone: true,
  imports: [DecimalPipe, ExtractionListComponent, StackedCellDirective, StackedRowsDirective, TablePaginationComponent],
  host: { class: 'block' },
  template: `
    <section class="p-4 rounded-md border border-border bg-surface space-y-3 text-xs text-link" data-testid="review-counter-card">
      <header class="flex flex-wrap items-center justify-between gap-2">
        <h2 class="text-sm font-bold">{{ count()?.counterName || 'Mostrador' }}</h2>
        <span data-testid="counter-summary" class="font-semibold">{{ summary() }}</span>
      </header>

      @if (loadFailed()) {
        <p role="alert" class="text-bodytext">No se pudo cargar el mostrador.</p>
      } @else if (count(); as current) {
        <div class="rounded-md border border-border">
          <table appStackedRows class="w-full text-left text-xs border-collapse">
            <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext">
              <tr>
                <th class="py-2.5 px-3">Producto</th>
                <th class="py-2.5 px-3 text-right">Al abrir</th>
                <th class="py-2.5 px-3 text-right">Esperado</th>
                <th class="py-2.5 px-3 text-right">Contado</th>
                <th class="py-2.5 px-3 text-right">Diferencia</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (line of visible(); track line.itemId) {
                <tr role="row" [attr.data-testid]="'counter-line-' + line.code">
                  <td appStackedCell="title" class="py-2.5 px-3">
                    <span class="block font-semibold">{{ line.name }}</span>
                    <span class="text-xs font-normal text-bodytext">{{ line.code }} · {{ line.unit }}</span>
                    @if (line.openingDifference) {
                      <span class="block text-xs font-normal text-bodytext">Al abrir se corrigió {{ line.openingDifference | number: '1.0-2' }}</span>
                    }
                    @if (line.zeroReason) {
                      <span class="block text-xs font-normal text-bodytext">Sin existencias: {{ line.zeroReason }}</span>
                    }
                  </td>
                  <td appStackedCell="value" stackedLabel="Al abrir" class="py-2.5 px-3 text-right font-mono">
                    {{ line.openingQuantity === null ? '—' : (line.openingQuantity | number: '1.0-2') }}
                  </td>
                  <td appStackedCell="value" stackedLabel="Esperado" class="py-2.5 px-3 text-right font-mono">
                    {{ line.expectedQuantity === null ? '—' : (line.expectedQuantity | number: '1.0-2') }}
                  </td>
                  <td appStackedCell="value" stackedLabel="Contado" class="py-2.5 px-3 text-right font-mono">
                    {{ line.countedQuantity === null ? '—' : (line.countedQuantity | number: '1.0-2') }}
                  </td>
                  <td appStackedCell="status" class="py-2.5 px-3 text-right font-mono font-bold">
                    @if (line.difference === null) {
                      —
                    } @else if (line.difference === 0) {
                      0
                    } @else {
                      <span [class]="line.difference < 0 ? 'text-error' : 'text-warning'">
                        {{ line.difference > 0 ? '+' : '' }}{{ line.difference | number: '1.0-2' }}
                      </span>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
          <app-table-pagination
            testId="review-counter-pagination"
            itemLabel="productos"
            [pageSizeOptions]="[5, 10, 20]"
            [page]="page()"
            [pageSize]="pageSize()"
            [totalItems]="ordered().length"
            (pageChange)="page.set($event)"
            (pageSizeChange)="pageSize.set($event)"
          ></app-table-pagination>
        </div>

        <app-extraction-list [extractions]="current.extractions ?? []"></app-extraction-list>

        @if (shift().counter?.cashierNotes) {
          <p class="p-2.5 rounded-md bg-canvas border border-border">
            <span class="block text-[11px] font-semibold uppercase tracking-wider text-bodytext">Nota del cajero</span>
            {{ shift().counter?.cashierNotes }}
          </p>
        }
        @if (shift().counter?.status === 'RETURNED' && shift().counter?.returnReason) {
          <p class="p-2.5 rounded-md bg-lighterror border border-error/40">
            <span class="block text-[11px] font-semibold uppercase tracking-wider">Devuelto para revisar</span>
            {{ shift().counter?.returnReason }}
          </p>
        }
      } @else {
        <p class="text-bodytext">Cargando mostrador…</p>
      }

      <ng-content></ng-content>
    </section>
  `,
})
export class ShiftCounterCardComponent {
  private readonly counterService = inject(CounterService);

  readonly shift = input.required<CashShiftDto>();

  readonly count = signal<CounterCountDto | null>(null);
  readonly loadFailed = signal(false);

  readonly summary = computed(() => counterSummary(this.shift()));

  /** Primero lo que no cuadra. */
  readonly ordered = computed(() =>
    [...(this.count()?.lines ?? [])].sort((a, b) => Number(!!b.difference) - Number(!!a.difference))
  );
  readonly pageSize = signal(5);
  readonly page = linkedSignal({ source: () => [this.count(), this.pageSize()], computation: () => 0 });
  readonly visible = computed(() => {
    const start = this.page() * this.pageSize();
    return this.ordered().slice(start, start + this.pageSize());
  });

  constructor() {
    effect(() => {
      // Se recarga también cuando el turno cambia de estado tras una devolución.
      const shift = this.shift();
      untracked(() => this.load(shift.id));
    });
  }

  private load(shiftId: string): void {
    this.loadFailed.set(false);
    this.counterService.get(shiftId).subscribe({
      next: (count) => this.count.set(count),
      error: () => this.loadFailed.set(true),
    });
  }
}
