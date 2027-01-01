import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input, linkedSignal, output, signal } from '@angular/core';
import { CashShiftDto, ServiceSessionOverviewDto } from '../../../../core/models/finance.models';
import { ReplenishmentRunDto } from '../../../../core/models/replenishment.models';
import {
  BadgeComponent,
  ShiftStatusBadgeComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../../shared/components/ui';
import { isBalancedInReview, isUnfinished, shiftSales } from '../../shift-summary.utils';
import { ShiftCashDifferenceComponent } from '../shift-cash-difference/shift-cash-difference.component';

/** Entrada de Supervisión de Ventas: la jornada de hoy, sus turnos y las jornadas anteriores. */
@Component({
  selector: 'app-jornadas-view',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    BadgeComponent,
    ShiftStatusBadgeComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
    ShiftCashDifferenceComponent,
  ],
  host: { class: 'block' },
  templateUrl: './jornadas-view.component.html',
})
export class JornadasViewComponent {
  /** Jornada abierta, si la hay. */
  readonly current = input<ServiceSessionOverviewDto | null>(null);
  readonly past = input<ServiceSessionOverviewDto[]>([]);
  /** Turnos de días anteriores que siguen en revisión. */
  readonly olderToReview = input(0);
  readonly pendingAuthorizations = input(0);
  /** Fecha de hoy (yyyy-MM-dd) en la zona de la sucursal. */
  readonly today = input.required<string>();
  readonly submitting = input(false);
  readonly replenishment = input<ReplenishmentRunDto | null>(null);
  /** Hay productos configurados para pasar al mostrador. */
  readonly canReplenish = input(false);

  readonly openSession = output<void>();
  readonly replenish = output<void>();
  readonly closeSession = output<ServiceSessionOverviewDto>();
  readonly consolidate = output<string[]>();
  readonly review = output<string>();
  readonly showReviewQueue = output<void>();
  readonly showAuthorizations = output<void>();
  readonly viewSession = output<ServiceSessionOverviewDto>();

  readonly sales = shiftSales;

  /** Sin reposición configurada ni registrada no se muestra nada. */
  readonly showReplenishment = computed(() => {
    const run = this.replenishment();
    return !!run && (run.status !== 'PENDING' || this.canReplenish());
  });

  readonly menuNames = computed(() => {
    const session = this.current()?.session;
    return session?.menuNames?.join(' + ') || session?.dailyMenuName || 'Catálogo Completo';
  });

  private readonly balancedIds = computed(() =>
    (this.current()?.shifts ?? []).filter(isBalancedInReview).map((shift) => shift.id)
  );
  readonly balancedCount = computed(() => this.balancedIds().length);

  readonly shiftsSummary = computed(() => {
    const shifts = this.current()?.shifts ?? [];
    const open = shifts.filter((s) => s.status === 'OPEN' || s.status === 'CLOSING').length;
    const inReview = shifts.filter((s) => s.status === 'IN_REVIEW').length;
    return `${open} ${open === 1 ? 'abierto' : 'abiertos'}, ${inReview} en revisión`;
  });

  readonly closeBlockers = computed(() => {
    const unfinished = (this.current()?.shifts ?? []).filter(isUnfinished).length;
    const pending = this.pendingAuthorizations();
    const parts = [
      unfinished ? `cerrar ${unfinished} ${unfinished === 1 ? 'turno' : 'turnos'}` : '',
      pending ? `resolver ${pending} ${pending === 1 ? 'autorización' : 'autorizaciones'}` : '',
    ].filter(Boolean);
    return parts.length ? `Falta ${parts.join(' y ')}.` : '';
  });

  readonly pageSize = signal(5);
  readonly page = linkedSignal({ source: () => [this.past(), this.pageSize()], computation: () => 0 });
  readonly visiblePast = computed(() => {
    const start = this.page() * this.pageSize();
    return this.past().slice(start, start + this.pageSize());
  });

  consolidateBalanced(): void {
    this.consolidate.emit(this.balancedIds());
  }

  totalSales(overview: ServiceSessionOverviewDto): number {
    return overview.totalCashSales + overview.totalCardSales + overview.totalOtherSales;
  }

  needsReview(overview: ServiceSessionOverviewDto): boolean {
    return overview.shifts.some((shift) => shift.status === 'IN_REVIEW' || shift.status === 'RETURNED');
  }

  /** Sin conteo todavía no hay diferencia que sumar. */
  difference(overview: ServiceSessionOverviewDto): number | null {
    return overview.shifts.some((shift) => shift.difference !== null && shift.difference !== undefined)
      ? overview.totalDifference
      : null;
  }

  isShared(shift: CashShiftDto): boolean {
    return shift.sharingMode === 'SHARED';
  }
}
