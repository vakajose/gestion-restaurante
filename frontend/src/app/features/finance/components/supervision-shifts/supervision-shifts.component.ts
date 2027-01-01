import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input, linkedSignal, model, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CashShiftDto, ShiftStatus, formatShiftStatusLabel } from '../../../../core/models/finance.models';
import {
  BadgeComponent,
  ShiftStatusBadgeComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../../shared/components/ui';
import { counterDiffers, counterSummary, isBalancedInReview, shiftSales } from '../../shift-summary.utils';
import { ShiftCashDifferenceComponent } from '../shift-cash-difference/shift-cash-difference.component';

export interface ShiftFilters {
  start: string;
  end: string;
  cashierId: string;
  status: ShiftStatus | 'ALL';
  difference: 'ALL' | 'SHORT' | 'OVER' | 'BALANCED';
}

export const DEFAULT_SHIFT_FILTERS: ShiftFilters = {
  start: '',
  end: '',
  cashierId: 'ALL',
  status: 'IN_REVIEW',
  difference: 'ALL',
};

const STATUSES: ShiftStatus[] = ['IN_REVIEW', 'RETURNED', 'CONSOLIDATED', 'OPEN', 'CLOSING'];

/** Turnos de cualquier fecha, con los que están por revisar primero (especificación §6.2). */
@Component({
  selector: 'app-supervision-shifts',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    BadgeComponent,
    ShiftStatusBadgeComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
    ShiftCashDifferenceComponent,
  ],
  host: { class: 'block' },
  templateUrl: './supervision-shifts.component.html',
})
export class SupervisionShiftsComponent {
  readonly shifts = input.required<CashShiftDto[]>();
  readonly cashiers = input<{ id: string; name: string }[]>([]);
  readonly filters = model.required<ShiftFilters>();
  readonly submitting = input(false);

  readonly review = output<string>();
  readonly consolidate = output<string[]>();
  readonly exportList = output<void>();

  readonly statuses = STATUSES;
  readonly statusLabel = formatShiftStatusLabel;
  readonly sales = shiftSales;
  readonly counterSummary = counterSummary;
  readonly counterDiffers = counterDiffers;
  readonly hasCounters = computed(() => this.shifts().some((shift) => !!shift.counter));
  readonly showFilters = signal(false);

  readonly activeFilters = computed(() => {
    const f = this.filters();
    return [f.start, f.end, f.cashierId !== 'ALL', f.status !== 'ALL', f.difference !== 'ALL'].filter(Boolean).length;
  });

  private readonly balancedIds = computed(() => this.shifts().filter(isBalancedInReview).map((shift) => shift.id));
  readonly balancedCount = computed(() => this.balancedIds().length);

  readonly totals = computed(() => {
    const differences = this.shifts().map((shift) => shift.difference ?? 0);
    return {
      toReview: this.shifts().filter((shift) => shift.status === 'IN_REVIEW').length,
      withDifference: this.shifts().filter((shift) => (shift.difference ?? 0) !== 0 || counterDiffers(shift)).length,
      shortage: -differences.filter((difference) => difference < 0).reduce((sum, value) => sum + value, 0),
      surplus: differences.filter((difference) => difference > 0).reduce((sum, value) => sum + value, 0),
    };
  });

  readonly pageSize = signal(10);
  readonly page = linkedSignal({ source: () => [this.shifts(), this.pageSize()], computation: () => 0 });
  readonly visible = computed(() => {
    const start = this.page() * this.pageSize();
    return this.shifts().slice(start, start + this.pageSize());
  });

  patch(change: Partial<ShiftFilters>): void {
    this.filters.update((filters) => ({ ...filters, ...change }));
  }

  consolidateBalanced(): void {
    this.consolidate.emit(this.balancedIds());
  }

  isShared(shift: CashShiftDto): boolean {
    return shift.sharingMode === 'SHARED';
  }
}
