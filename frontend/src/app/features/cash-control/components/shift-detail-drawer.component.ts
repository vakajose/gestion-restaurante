import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input, output } from '@angular/core';
import { ShiftAuditDetailDto } from '../../../core/models/finance.models';
import { DrawerComponent, ShiftHistoryComponent, ShiftStatusBadgeComponent } from '../../../shared/components/ui';
import { ShiftDifferenceBadgeComponent } from './shift-difference-badge.component';

/** Detalle de un cierre propio: arqueo, ventas por medio de pago, gastos y anulaciones (TASK-1126). */
@Component({
  selector: 'app-shift-detail-drawer',
  standalone: true,
  imports: [DatePipe, DecimalPipe, DrawerComponent, ShiftDifferenceBadgeComponent, ShiftHistoryComponent, ShiftStatusBadgeComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer [isOpen]="detail() !== null" title="Detalle del turno" width="lg" [closeOnBackdrop]="true" (closed)="closed.emit()">
      @if (detail(); as d) {
        <div class="space-y-5 text-xs text-link" data-testid="my-shift-detail">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <p class="text-bodytext">
              {{ d.shift.openedAt | date: 'dd/MM/yyyy HH:mm' }} – {{ d.shift.closedAt | date: 'dd/MM/yyyy HH:mm' }}
            </p>
            <app-shift-status-badge [status]="d.shift.status"></app-shift-status-badge>
          </div>
          @for (note of notes(); track note.label) {
            <p><strong>{{ note.label }}:</strong> {{ note.text }}</p>
          }

          <section class="p-4 rounded-md bg-canvas border border-border space-y-2">
            <h3 class="font-bold uppercase tracking-wider text-[11px]">Arqueo de efectivo</h3>
            @for (row of cashRows(); track row.label) {
              <div class="flex justify-between">
                <span class="text-bodytext">{{ row.label }}</span>
                <strong>Bs. {{ row.value | number: '1.2-2' }}</strong>
              </div>
            }
            <div class="flex justify-between items-center pt-2 border-t border-border">
              <span class="font-semibold">Diferencia</span>
              <app-shift-difference-badge [difference]="d.shift.difference"></app-shift-difference-badge>
            </div>
          </section>

          <section class="space-y-2">
            <h3 class="font-bold uppercase tracking-wider text-[11px]">Ventas por medio de pago</h3>
            @for (row of salesRows(); track row.label) {
              <div class="flex justify-between">
                <span class="text-bodytext">{{ row.label }}</span>
                <strong>Bs. {{ row.value | number: '1.2-2' }}</strong>
              </div>
            }
          </section>

          <section class="space-y-2">
            <h3 class="font-bold uppercase tracking-wider text-[11px]">Gastos ({{ d.expenses.length }})</h3>
            @for (expense of d.expenses; track expense.id) {
              <div class="flex justify-between gap-3">
                <span class="text-bodytext truncate">{{ expense.description }}</span>
                <strong class="shrink-0">Bs. {{ expense.amount | number: '1.2-2' }}</strong>
              </div>
            } @empty {
              <p class="text-bodytext">Sin gastos registrados.</p>
            }
          </section>

          <section class="space-y-2">
            <h3 class="font-bold uppercase tracking-wider text-[11px]">Ventas del turno ({{ d.orders.length }})</h3>
            @for (order of d.orders; track order.id) {
              <div class="flex justify-between gap-3">
                <span class="text-bodytext truncate">#{{ order.ticketNumber }} · {{ order.createdAt | date: 'HH:mm' }}</span>
                <strong class="shrink-0" [class.line-through]="order.orderStatus === 'CANCELLED'">
                  Bs. {{ order.totalAmount | number: '1.2-2' }}
                </strong>
              </div>
            } @empty {
              <p class="text-bodytext">Sin ventas registradas.</p>
            }
          </section>

          <app-shift-history [events]="d.history"></app-shift-history>
        </div>
      }
    </app-drawer>
  `,
})
export class ShiftDetailDrawerComponent {
  readonly detail = input<ShiftAuditDetailDto | null>(null);
  readonly closed = output<void>();

  readonly cashRows = computed(() => {
    const shift = this.detail()?.shift;
    if (!shift) return [];
    return [
      { label: 'Fondo inicial', value: shift.initialCash },
      { label: 'Ventas en efectivo', value: shift.totalCashSales },
      { label: 'Gastos', value: shift.totalCashExpenses },
      { label: 'Devoluciones', value: shift.totalCashRefunds ?? 0 },
      { label: 'Efectivo esperado', value: shift.expectedCash ?? 0 },
      { label: 'Efectivo contado', value: shift.actualCash ?? 0 },
    ];
  });

  readonly notes = computed(() => {
    const shift = this.detail()?.shift;
    return [
      { label: 'Motivo de la devolución', text: shift?.returnReason },
      { label: 'Nota del cajero', text: shift?.cashierNotes },
      { label: 'Nota de la revisión', text: shift?.consolidationNotes },
    ].filter((note) => Boolean(note.text));
  });

  readonly salesRows = computed(() => {
    const d = this.detail();
    if (!d) return [];
    return [
      { label: 'Efectivo', value: d.cashSales },
      { label: 'QR', value: d.qrSales },
      { label: 'Tarjeta', value: d.cardSales },
      { label: 'Transferencia', value: d.transferSales },
    ];
  });
}
