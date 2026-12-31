import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, output, signal } from '@angular/core';
import { CashShiftDto } from '../../../core/models/finance.models';
import { FinanceService } from '../../../core/services/finance.service';
import { CardComponent, ShiftStatusBadgeComponent, StackedCellDirective, StackedRowsDirective, TablePaginationComponent } from '../../../shared/components/ui';
import { ShiftDifferenceBadgeComponent } from './shift-difference-badge.component';

/** Historial paginado de los turnos cerrados del propio cajero (TASK-1126). */
@Component({
  selector: 'app-my-shifts',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    CardComponent,
    ShiftStatusBadgeComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
    ShiftDifferenceBadgeComponent,
  ],
  host: { class: 'block' },
  template: `
    <app-card [noPadding]="true">
      @if (loadFailed()) {
        <div role="alert" class="py-12 text-center text-sm text-bodytext">
          No se pudieron cargar tus turnos.
          <button type="button" (click)="load(page())" class="text-primary font-semibold hover:underline cursor-pointer">Reintentar</button>
        </div>
      } @else if (!isLoading() && total() === 0) {
        <div class="py-12 text-center text-sm text-bodytext">Aún no tienes turnos cerrados.</div>
      } @else {
        <div class="overflow-x-auto" [attr.aria-busy]="isLoading()">
          <table appStackedRows class="w-full text-left text-xs text-link">
            <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext uppercase tracking-wider">
              <tr>
                <th class="py-2.5 px-3">Apertura</th>
                <th class="py-2.5 px-3">Cierre</th>
                <th class="py-2.5 px-3">Estado</th>
                <th class="py-2.5 px-3 text-right">Fondo inicial</th>
                <th class="py-2.5 px-3 text-right">Ventas</th>
                <th class="py-2.5 px-3 text-right">Efectivo esperado</th>
                <th class="py-2.5 px-3 text-right">Efectivo contado</th>
                <th class="py-2.5 px-3 text-center">Diferencia</th>
                <th class="py-2.5 px-3 text-center">Acciones</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (shift of shifts(); track shift.id) {
                <tr role="row" data-testid="my-shift-row" class="hover:bg-canvas/40 transition-colors">
                  <td appStackedCell="title" class="py-3 px-3 whitespace-nowrap">{{ shift.openedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                  <td appStackedCell="meta" stackedLabel="Cierre" class="py-3 px-3 whitespace-nowrap">{{ shift.closedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                  <td appStackedCell="value" stackedLabel="Estado" class="py-3 px-3">
                    <app-shift-status-badge [status]="shift.status"></app-shift-status-badge>
                  </td>
                  <td appStackedCell="value" stackedLabel="Fondo inicial" class="py-3 px-3 text-right">{{ shift.initialCash | number: '1.2-2' }}</td>
                  <td appStackedCell="value" stackedLabel="Ventas" class="py-3 px-3 text-right font-semibold">
                    {{ shift.totalCashSales + shift.totalCardSales + shift.totalOtherSales | number: '1.2-2' }}
                  </td>
                  <td appStackedCell="value" stackedLabel="Efectivo esperado" class="py-3 px-3 text-right">{{ shift.expectedCash | number: '1.2-2' }}</td>
                  <td appStackedCell="value" stackedLabel="Efectivo contado" class="py-3 px-3 text-right">{{ shift.actualCash | number: '1.2-2' }}</td>
                  <td appStackedCell="status" class="py-3 px-3 text-center">
                    <app-shift-difference-badge [difference]="shift.difference"></app-shift-difference-badge>
                  </td>
                  <td appStackedCell="action" class="py-3 px-3 text-center">
                    @if (shift.status === 'RETURNED') {
                      <button
                        type="button"
                        data-testid="my-shift-correct-btn"
                        [title]="shift.returnReason || ''"
                        (click)="correct.emit(shift)"
                        class="text-error font-semibold hover:underline cursor-pointer mr-3"
                      >
                        Corregir conteo
                      </button>
                    }
                    <button
                      type="button"
                      data-testid="my-shift-detail-btn"
                      (click)="viewDetail.emit(shift.id)"
                      class="text-primary font-semibold hover:underline cursor-pointer"
                    >
                      Ver detalle
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <app-table-pagination
          testId="my-shifts-pagination"
          itemLabel="turnos"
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
export class MyShiftsComponent implements OnInit {
  private readonly financeService = inject(FinanceService);

  readonly viewDetail = output<string>();
  readonly correct = output<CashShiftDto>();

  readonly shifts = signal<CashShiftDto[]>([]);
  readonly total = signal<number>(0);
  readonly page = signal<number>(0);
  readonly pageSize = signal<number>(10);
  readonly isLoading = signal<boolean>(true);
  readonly loadFailed = signal<boolean>(false);

  ngOnInit(): void {
    this.load(0);
  }

  onPageSizeChange(size: number): void {
    this.pageSize.set(size);
    this.load(0);
  }

  load(page: number): void {
    this.page.set(page);
    this.isLoading.set(true);
    this.financeService.getMyClosedShifts(page, this.pageSize()).subscribe({
      next: ({ items, total }) => {
        this.shifts.set(items);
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
