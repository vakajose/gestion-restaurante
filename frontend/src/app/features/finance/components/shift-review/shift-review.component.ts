import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, linkedSignal, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import {
  CashShiftDto,
  ShiftAuditDetailDto,
  formatExpenseTypeLabel,
  refundCsvRow,
} from '../../../../core/models/finance.models';
import { FinanceService } from '../../../../core/services/finance.service';
import { CompanyService } from '../../../../core/services/company.service';
import { BranchContextService } from '../../../../core/services/branch-context.service';
import { ReportingService } from '../../../../core/reporting/reporting.service';
import { FALLBACK_SHIFT_SUMMARY_TEMPLATE, ReportPrintService } from '../../../../core/reporting/report-print.service';
import { ReportTemplate } from '../../../../core/reporting/reporting.models';
import { exportToCsv } from '../../../../shared/utils/csv-exporter';
import {
  BadgeComponent,
  DrawerComponent,
  FormFieldComponent,
  IconComponent,
  ShiftHistoryComponent,
  ShiftStatusBadgeComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../../shared/components/ui';
import { ShiftCashDifferenceComponent } from '../shift-cash-difference/shift-cash-difference.component';
import { ShiftCounterCardComponent } from '../shift-counter-card/shift-counter-card.component';
import { ShiftRefundsTableComponent } from '../shift-refunds-table/shift-refunds-table.component';
import { ShiftSalesTableComponent } from '../shift-sales-table/shift-sales-table.component';

type DetailList = 'sales' | 'expenses' | 'refunds' | 'history';
type ReasonAction = 'RETURN' | 'RETURN_COUNTER' | 'REOPEN' | 'RELEASE';

const REASON_TEXTS: Record<ReasonAction, { title: string; label: string; confirm: string; done: string }> = {
  RETURN: {
    title: 'Devolver caja al cajero',
    label: '¿Qué debe revisar?',
    confirm: 'Devolver caja',
    done: 'Turno devuelto al cajero.',
  },
  RETURN_COUNTER: {
    title: 'Devolver mostrador al cajero',
    label: '¿Qué debe revisar?',
    confirm: 'Devolver mostrador',
    done: 'Mostrador devuelto al cajero.',
  },
  REOPEN: {
    title: 'Reabrir turno',
    label: '¿Por qué se reabre?',
    confirm: 'Reabrir turno',
    done: 'Turno reabierto.',
  },
  RELEASE: {
    title: 'Liberar cierre',
    label: '¿Por qué se libera?',
    confirm: 'Liberar cierre',
    done: 'Cierre liberado. El turno vuelve a estar abierto.',
  },
};

const APPROVAL_LABELS: Record<string, string> = {
  APPROVED: 'Aprobado',
  PENDING_APPROVAL: 'Pendiente',
  REJECTED: 'Rechazado',
};

/**
 * Revisión de un turno (especificación §6.3): su cuadre y el detalle de lo que pasó.
 * La usan quien supervisa y, sin acciones de administrador, el cajero en Mis Turnos.
 */
@Component({
  selector: 'app-shift-review',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    BadgeComponent,
    DrawerComponent,
    FormFieldComponent,
    IconComponent,
    ShiftHistoryComponent,
    ShiftStatusBadgeComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
    ShiftCashDifferenceComponent,
    ShiftCounterCardComponent,
    ShiftRefundsTableComponent,
    ShiftSalesTableComponent,
  ],
  host: { class: 'block' },
  templateUrl: './shift-review.component.html',
})
export class ShiftReviewComponent {
  private readonly financeService = inject(FinanceService);
  private readonly reportingService = inject(ReportingService);
  private readonly reportPrintService = inject(ReportPrintService);
  private readonly companyService = inject(CompanyService, { optional: true });
  private readonly branchContextService = inject(BranchContextService, { optional: true });

  readonly shiftId = input.required<string>();
  readonly supervising = input(false);

  /** Turno cargado, para nombrar el subnivel en el Topbar. */
  readonly loaded = output<CashShiftDto>();
  /** El turno cambió de estado: las listas que lo muestran deben recargarse. */
  readonly changed = output<void>();

  readonly detail = signal<ShiftAuditDetailDto | null>(null);
  readonly loadFailed = signal(false);
  readonly submitting = signal(false);
  readonly printing = signal(false);
  readonly feedback = signal<{ type: 'success' | 'error'; text: string } | null>(null);
  readonly list = signal<DetailList>('sales');
  readonly showBreakdown = signal(false);
  readonly note = signal('');
  readonly reasonAction = signal<ReasonAction | null>(null);
  readonly reason = signal('');

  readonly formatExpenseType = formatExpenseTypeLabel;
  readonly approvalLabels = APPROVAL_LABELS;
  readonly reasonText = computed(() => REASON_TEXTS[this.reasonAction() ?? 'RETURN']);

  readonly shift = computed(() => this.detail()?.shift ?? null);
  readonly inReview = computed(() => this.supervising() && this.shift()?.status === 'IN_REVIEW');
  /** Cada cuadre se devuelve por separado: el otro puede devolverse mientras el primero espera. */
  readonly canReturnCash = computed(() => this.inReview() || (this.awaitsCashier() && !this.shift()?.returnReason));
  readonly canReturnCounter = computed(
    () => !!this.shift()?.counter && (this.inReview() || (this.awaitsCashier() && this.shift()?.counter?.status !== 'RETURNED'))
  );
  private readonly awaitsCashier = computed(() => this.supervising() && this.shift()?.status === 'RETURNED');
  readonly hasDifference = computed(
    () => (this.shift()?.difference ?? 0) !== 0 || (this.shift()?.counter?.productsWithDifference ?? 0) > 0
  );
  readonly canConsolidate = computed(
    () => !this.submitting() && (!this.hasDifference() || this.note().trim().length > 0)
  );

  readonly lists = computed(() => {
    const detail = this.detail();
    return [
      { key: 'sales' as const, label: 'Ventas', count: detail?.orders.length },
      { key: 'expenses' as const, label: 'Gastos', count: detail?.expenses.length },
      { key: 'refunds' as const, label: 'Devoluciones', count: detail?.refunds.length },
      { key: 'history' as const, label: 'Historial', count: undefined },
    ];
  });

  readonly otherMethods = computed(() => {
    const detail = this.detail();
    return detail
      ? [
          { label: 'QR', amount: detail.qrSales },
          { label: 'Tarjeta', amount: detail.cardSales },
          { label: 'Transferencia', amount: detail.transferSales },
        ]
      : [];
  });

  readonly expensePageSize = signal(5);
  readonly expensePage = linkedSignal({
    source: () => [this.detail(), this.expensePageSize()],
    computation: () => 0,
  });
  readonly visibleExpenses = computed(() => {
    const start = this.expensePage() * this.expensePageSize();
    return this.detail()?.expenses.slice(start, start + this.expensePageSize()) ?? [];
  });

  constructor() {
    effect(() => {
      const id = this.shiftId();
      untracked(() => {
        this.detail.set(null);
        this.feedback.set(null);
        this.note.set('');
        this.reasonAction.set(null);
        this.list.set('sales');
        this.load(id);
      });
    });
  }

  private load(shiftId: string): void {
    this.loadFailed.set(false);
    this.financeService.getShiftAuditDetail(shiftId).subscribe({
      next: (detail) => {
        this.detail.set(detail);
        this.loaded.emit(detail.shift);
      },
      error: () => this.loadFailed.set(true),
    });
  }

  consolidate(): void {
    const shift = this.shift();
    if (!shift || !this.canConsolidate()) return;
    this.run(
      this.financeService.consolidateShift(shift.id, this.note().trim() || undefined),
      'Turno consolidado.'
    );
  }

  askReason(action: ReasonAction): void {
    this.reason.set('');
    this.reasonAction.set(action);
  }

  confirmReason(): void {
    const shift = this.shift();
    const action = this.reasonAction();
    const reason = this.reason().trim();
    if (!shift || !action || !reason) return;

    const request: Record<ReasonAction, () => Observable<CashShiftDto>> = {
      RETURN: () => this.financeService.returnShift(shift.id, reason),
      RETURN_COUNTER: () => this.financeService.returnShift(shift.id, reason, 'COUNTER'),
      REOPEN: () => this.financeService.reopenShift(shift.id, reason),
      RELEASE: () => this.financeService.cancelClosing(shift.id, reason),
    };
    this.run(request[action](), REASON_TEXTS[action].done);
  }

  private run(request: Observable<CashShiftDto>, done: string): void {
    this.submitting.set(true);
    this.feedback.set(null);
    request.subscribe({
      next: () => {
        this.submitting.set(false);
        this.reasonAction.set(null);
        this.note.set('');
        this.feedback.set({ type: 'success', text: done });
        this.load(this.shiftId());
        this.changed.emit();
      },
      error: (err) => {
        this.submitting.set(false);
        const text = err.error?.detail || err.error?.message || 'No se pudo guardar la revisión del turno.';
        this.feedback.set({ type: 'error', text });
      },
    });
  }

  printSummary(): void {
    const detail = this.detail();
    if (!detail) return;
    this.printing.set(true);

    const print = (template: ReportTemplate) => {
      const data = this.reportPrintService.buildShiftSummaryData(detail.shift, {
        auditDetail: detail,
        company: this.companyService?.printableCompany?.() ?? null,
        branch: this.branchContextService?.activeBranch?.() ?? null,
        cashierName: detail.shift.openedByName,
      });
      this.reportPrintService
        .printDocument(template, data as unknown as Record<string, unknown>, `Acta Turno #${data.shiftCode}`)
        .then(() => this.printing.set(false))
        .catch(() => {
          this.printing.set(false);
          this.feedback.set({ type: 'error', text: 'Error al imprimir el acta de turno.' });
        });
    };

    this.reportingService.resolveTemplate('FINANCE', 'SHIFT_SUMMARY', detail.shift.branchId).subscribe({
      next: (template) => print(template || FALLBACK_SHIFT_SUMMARY_TEMPLATE),
      error: () => print(FALLBACK_SHIFT_SUMMARY_TEMPLATE),
    });
  }

  exportCsv(): void {
    const detail = this.detail();
    if (!detail) return;

    const headers = [
      'Tipo de Registro',
      'Ticket / ID',
      'Fecha / Hora',
      'Cliente / Concepto',
      'Medio de Pago / Categoría',
      'Monto (Bs.)',
      'Estado',
    ];
    const sales = detail.orders.map((order) => [
      'VENTA',
      order.ticketNumber || order.id,
      order.createdAt,
      order.customerName || 'Consumidor Final',
      order.paymentMethod,
      order.totalAmount,
      order.orderStatus,
    ]);
    const expenses = detail.expenses.map((expense) => [
      'GASTO',
      expense.id.substring(0, 8),
      expense.expenseDate || expense.createdAt,
      expense.description,
      expense.expenseType,
      expense.amount,
      expense.approvalStatus,
    ]);

    exportToCsv(`detalle_turno_${detail.shift.id.substring(0, 8)}.csv`, headers, [
      ...sales,
      ...expenses,
      ...detail.refunds.map(refundCsvRow),
    ]);
  }
}
