import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input, output } from '@angular/core';
import { ServiceSessionOverviewDto } from '../../../../core/models/finance.models';
import { DrawerComponent, ShiftStatusBadgeComponent } from '../../../../shared/components/ui';
import { shiftSales } from '../../shift-summary.utils';
import { ShiftCashDifferenceComponent } from '../shift-cash-difference/shift-cash-difference.component';

/** Totales de una jornada y acceso a cada uno de sus turnos. */
@Component({
  selector: 'app-session-summary-drawer',
  standalone: true,
  imports: [DecimalPipe, DrawerComponent, ShiftStatusBadgeComponent, ShiftCashDifferenceComponent],
  host: { class: 'contents' },
  template: `
    <app-drawer
      data-testid="session-consolidation-drawer"
      width="lg"
      [isOpen]="overview() !== null"
      title="Resumen de la jornada"
      [subtitle]="subtitle()"
      (closed)="closed.emit()"
    >
      @if (overview(); as ov) {
        <div class="space-y-4 text-xs text-link" data-testid="session-consolidation-modal">
          <dl class="grid grid-cols-2 gap-3">
            @for (total of totals(); track total.label) {
              <div class="p-3 rounded-md bg-canvas border border-border">
                <dt class="text-bodytext">{{ total.label }}</dt>
                <dd class="text-base font-bold font-mono mt-0.5">{{ total.value }}</dd>
              </div>
            }
          </dl>

          <div class="p-3 rounded-md bg-canvas border border-border space-y-2" data-testid="session-payment-breakdown">
            <h3 class="text-[11px] font-bold uppercase tracking-wider text-bodytext">Ventas por medio de pago</h3>
            <dl class="grid grid-cols-2 gap-2">
              @for (method of breakdown(); track method.label) {
                <div class="flex justify-between gap-2">
                  <dt class="text-bodytext">{{ method.label }}</dt>
                  <dd class="font-mono font-semibold">Bs. {{ method.amount | number: '1.2-2' }}</dd>
                </div>
              }
            </dl>
          </div>

          @if (ov.shifts.length > 0) {
            <ul class="divide-y divide-border rounded-md border border-border">
              @for (shift of ov.shifts; track shift.id) {
                <li class="flex items-center justify-between gap-3 p-3">
                  <div class="min-w-0">
                    <span class="block font-semibold truncate">{{ shift.openedByName || 'Cajero' }}</span>
                    <span class="text-bodytext">Bs. {{ sales(shift) | number: '1.2-2' }} · </span>
                    <app-shift-cash-difference [difference]="shift.difference"></app-shift-cash-difference>
                  </div>
                  <div class="flex items-center gap-2 shrink-0">
                    <app-shift-status-badge [status]="shift.status"></app-shift-status-badge>
                    <button type="button" (click)="review.emit(shift.id)" class="text-primary font-semibold hover:underline cursor-pointer">Ver</button>
                  </div>
                </li>
              }
            </ul>
          }
        </div>
      }
    </app-drawer>
  `,
})
export class SessionSummaryDrawerComponent {
  readonly overview = input<ServiceSessionOverviewDto | null>(null);
  readonly closed = output<void>();
  readonly review = output<string>();

  readonly sales = shiftSales;

  readonly subtitle = computed(() => {
    const session = this.overview()?.session;
    if (!session) return '';
    const date = new DatePipe('en-US').transform(session.serviceDate, 'dd/MM/yyyy');
    return `${date} · ${session.menuNames?.join(' + ') || 'Catálogo Completo'}`;
  });

  readonly totals = computed(() => {
    const ov = this.overview();
    if (!ov) return [];
    const money = (amount: number) => `Bs. ${amount.toFixed(2)}`;
    return [
      { label: 'Turnos cerrados', value: String(ov.closedShiftsCount) },
      { label: 'Fondo inicial', value: money(ov.totalInitialCash) },
      { label: 'Gastos', value: money(ov.totalCashExpenses) },
      { label: 'Devoluciones en efectivo', value: money(ov.totalCashRefunds) },
      { label: 'Efectivo esperado', value: money(ov.totalExpectedCash) },
      { label: 'Efectivo contado', value: money(ov.totalActualCash) },
      { label: 'Diferencia neta', value: money(ov.totalDifference) },
    ];
  });

  readonly breakdown = computed(() => {
    const ov = this.overview();
    if (!ov) return [];
    const map = ov.salesByPaymentMethod;
    const detailed = map && Object.keys(map).length > 0;
    return [
      { label: 'Efectivo', amount: Number(map?.['CASH'] ?? ov.totalCashSales) },
      { label: 'QR', amount: Number(detailed ? (map['QR'] ?? 0) : ov.totalOtherSales) },
      { label: 'Tarjeta', amount: Number(map?.['CARD'] ?? ov.totalCardSales) },
      { label: 'Transferencia', amount: Number(map?.['TRANSFER'] ?? 0) },
    ];
  });
}
