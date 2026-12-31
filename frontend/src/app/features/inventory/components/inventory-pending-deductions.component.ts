import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { Subscription } from 'rxjs';
import { PendingDeductionDto, PendingDeductionStatus } from '../../../core/models/inventory.models';
import { InventoryService } from '../../../core/services/inventory.service';
import {
  BadgeComponent,
  CardComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../shared/components/ui';

/** Ventas cobradas cuyo stock no se descontó (TASK-1138). Solo lectura: el sistema las reintenta. */
@Component({
  selector: 'app-inventory-pending-deductions',
  standalone: true,
  imports: [
    DatePipe,
    BadgeComponent,
    CardComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
  ],
  host: { class: 'block' },
  template: `
    <app-card [noPadding]="true">
      <div class="p-4 border-b border-border flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <p class="text-sm text-bodytext">
          @if (coveredByCount()) {
            No se descontaron porque un conteo posterior ya corrigió su stock.
          } @else {
            Estas ventas se cobraron, pero su stock aún no se descontó. El sistema lo reintenta solo.
          }
        </p>
        <label class="flex items-center gap-2 text-xs font-semibold text-bodytext shrink-0">
          Mostrar
          <select
            data-testid="pending-deductions-filter"
            class="form-control text-xs"
            (change)="show($any($event.target).value === 'covered')"
          >
            <option value="pending">Pendientes</option>
            <option value="covered">Cubiertas por un conteo</option>
          </select>
        </label>
      </div>

      @if (loadFailed()) {
        <div role="alert" class="py-12 text-center text-sm text-bodytext">
          No se pudieron cargar las ventas.
          <button type="button" (click)="load(page())" class="text-primary font-semibold hover:underline cursor-pointer">Reintentar</button>
        </div>
      } @else if (!isLoading() && total() === 0) {
        <div data-testid="pending-deductions-empty" class="py-12 text-center text-sm text-bodytext">
          {{ coveredByCount() ? 'Ninguna venta quedó cubierta por un conteo.' : 'Todas las ventas descontaron su stock.' }}
        </div>
      } @else {
        <div class="overflow-x-auto" [attr.aria-busy]="isLoading()">
          <table appStackedRows class="w-full text-left text-xs text-link">
            <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext uppercase tracking-wider">
              <tr>
                <th class="py-2.5 px-4">Ticket</th>
                <th class="py-2.5 px-3">Vendido el</th>
                <th class="py-2.5 px-3">Productos</th>
                @if (coveredByCount()) {
                  <th class="py-2.5 px-3">Contado el</th>
                }
                <th class="py-2.5 px-4">Estado</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (sale of sales(); track $index) {
                <tr role="row" data-testid="pending-deduction-row">
                  <td appStackedCell="title" class="py-3 px-4 font-semibold whitespace-nowrap">{{ sale.ticketNumber }}</td>
                  <td appStackedCell="value" stackedLabel="Vendido" class="py-3 px-3 whitespace-nowrap">{{ sale.soldAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                  <td appStackedCell="meta" class="py-3 px-3">{{ sale.products }}</td>
                  @if (coveredByCount()) {
                    <td appStackedCell="value" stackedLabel="Contado" class="py-3 px-3 whitespace-nowrap">{{ sale.countedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                  }
                  <td appStackedCell="status" class="py-3 px-4">
                    @switch (sale.status) {
                      @case ('NEEDS_ATTENTION') {
                        <app-badge size="sm" color="error">Requiere atención</app-badge>
                        <div class="mt-1 text-[11px] text-bodytext">Soporte ya puede verla</div>
                      }
                      @case ('COVERED_BY_COUNT') {
                        <app-badge size="sm" color="success">Ajustado por conteo</app-badge>
                      }
                      @default {
                        <app-badge size="sm" color="warning">Reintentando</app-badge>
                      }
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <app-table-pagination
          testId="pending-deductions-pagination"
          itemLabel="ventas"
          [page]="page()"
          [pageSize]="pageSize()"
          [totalItems]="total()"
          (pageChange)="load($event)"
          (pageSizeChange)="onPageSizeChange($event)"
        ></app-table-pagination>
      }
    </app-card>
  `,
})
export class InventoryPendingDeductionsComponent {
  private readonly inventoryService = inject(InventoryService);
  private request?: Subscription;

  readonly branchId = input.required<string>();

  readonly coveredByCount = signal<boolean>(false);
  readonly sales = signal<PendingDeductionDto[]>([]);
  readonly total = signal<number>(0);
  readonly page = signal<number>(0);
  readonly pageSize = signal<number>(10);
  readonly isLoading = signal<boolean>(true);
  readonly loadFailed = signal<boolean>(false);

  constructor() {
    effect(() => {
      this.branchId();
      untracked(() => this.load(0));
    });
  }

  show(coveredByCount: boolean): void {
    this.coveredByCount.set(coveredByCount);
    this.sales.set([]);
    this.load(0);
  }

  onPageSizeChange(size: number): void {
    this.pageSize.set(size);
    this.load(0);
  }

  load(page: number): void {
    const status: PendingDeductionStatus | null = this.coveredByCount() ? 'COVERED_BY_COUNT' : null;
    this.page.set(page);
    this.isLoading.set(true);
    this.request?.unsubscribe();
    this.request = this.inventoryService
      .getPendingDeductions(this.branchId(), status, page, this.pageSize())
      .subscribe({
        next: ({ items, total }) => {
          this.sales.set(items);
          this.total.set(total);
          this.loadFailed.set(false);
          this.isLoading.set(false);
        },
        error: () => {
          this.loadFailed.set(true);
          this.isLoading.set(false);
        },
      });
  }
}
