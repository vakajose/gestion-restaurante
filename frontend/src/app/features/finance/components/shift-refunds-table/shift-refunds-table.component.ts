import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input, linkedSignal, signal } from '@angular/core';
import { REFUND_SOURCE_LABELS, ShiftRefundDto } from '../../../../core/models/finance.models';
import { cancellationReasonLabel } from '../../../../core/models/pos.models';
import {
  BadgeComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../../shared/components/ui';

/** Devoluciones registradas en un turno y de dónde salió cada una (especificación §3.3). */
@Component({
  selector: 'app-shift-refunds-table',
  standalone: true,
  imports: [DatePipe, DecimalPipe, BadgeComponent, StackedCellDirective, StackedRowsDirective, TablePaginationComponent],
  template: `
    <div class="rounded-xl border border-border bg-surface" data-testid="shift-refunds">
      @if (refunds().length === 0) {
        <p class="py-10 text-center text-xs text-bodytext">No hay devoluciones en este turno.</p>
      } @else {
        <table appStackedRows class="w-full text-left text-xs border-collapse">
          <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext">
            <tr>
              <th class="py-2.5 px-3">Fecha y hora</th>
              <th class="py-2.5 px-3">Venta</th>
              <th class="py-2.5 px-3 text-right">Monto</th>
              <th class="py-2.5 px-3">Medio</th>
              <th class="py-2.5 px-3">De dónde salió</th>
              <th class="py-2.5 px-3">Solicitó</th>
              <th class="py-2.5 px-3">Autorizó</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-border">
            @for (refund of visible(); track refund.id) {
              <tr role="row">
                <td appStackedCell="meta" class="py-2.5 px-3">{{ refund.createdAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td appStackedCell="title" class="py-2.5 px-3">
                  <span class="block font-bold text-link">#{{ refund.ticketNumber }}</span>
                  <span class="text-bodytext">{{ reasonLabel(refund.reason) }}</span>
                  @if (refund.fromEarlierShift) {
                    <app-badge color="neutral" size="sm">Venta de un turno anterior</app-badge>
                  }
                </td>
                <td appStackedCell="status" class="py-2.5 px-3 text-right font-mono font-bold">Bs. {{ refund.amount | number: '1.2-2' }}</td>
                <td appStackedCell="value" stackedLabel="Medio" class="py-2.5 px-3">{{ refund.method === 'CASH' ? 'Efectivo' : 'Digital' }}</td>
                <td appStackedCell="value" stackedLabel="De dónde salió" class="py-2.5 px-3">{{ sourceLabels[refund.source] }}</td>
                <td appStackedCell="value" stackedLabel="Solicitó" class="py-2.5 px-3">{{ refund.requestedByName || '—' }}</td>
                <td appStackedCell="value" stackedLabel="Autorizó" class="py-2.5 px-3">{{ refund.authorizedByName || '—' }}</td>
              </tr>
            }
          </tbody>
        </table>

        <dl class="flex flex-wrap gap-x-6 gap-y-1 p-3 border-t border-border bg-canvas text-xs">
          @for (total of totals(); track total.testId) {
            <div class="flex items-center gap-2" [attr.data-testid]="total.testId">
              <dt class="text-bodytext">{{ total.label }}</dt>
              <dd class="font-mono font-bold text-link">Bs. {{ total.amount | number: '1.2-2' }}</dd>
            </div>
          }
        </dl>

        <app-table-pagination
          [page]="page()"
          [pageSize]="pageSize()"
          [totalItems]="refunds().length"
          itemLabel="devoluciones"
          (pageChange)="page.set($event)"
          (pageSizeChange)="pageSize.set($event)"
        ></app-table-pagination>
      }
    </div>
  `,
})
export class ShiftRefundsTableComponent {
  readonly refunds = input.required<ShiftRefundDto[]>();

  readonly pageSize = signal(10);
  /** Vuelve a la primera página al cambiar de turno o de tamaño. */
  readonly page = linkedSignal({ source: () => [this.refunds(), this.pageSize()], computation: () => 0 });

  readonly sourceLabels = REFUND_SOURCE_LABELS;
  readonly reasonLabel = cancellationReasonLabel;

  readonly visible = computed(() => {
    const start = this.page() * this.pageSize();
    return this.refunds().slice(start, start + this.pageSize());
  });

  readonly totals = computed(() => [
    { testId: 'refunded-cash', label: 'Devuelto en efectivo', amount: this.sum('DRAWER') },
    { testId: 'refunded-digital', label: 'Devuelto en digital desde el turno', amount: this.sum('BUSINESS_ACCOUNT') },
    { testId: 'refunded-external', label: 'Asumido fuera del sistema', amount: this.sum('EXTERNAL') },
  ]);

  private sum(source: ShiftRefundDto['source']): number {
    return this.refunds()
      .filter((refund) => refund.source === source)
      .reduce((total, refund) => total + Number(refund.amount), 0);
  }
}
