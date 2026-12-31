import { Component, OnInit, effect, inject, input, output, signal, computed } from '@angular/core';
import { CommonModule, DecimalPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FinanceService } from '../../../../core/services/finance.service';
import { PosService } from '../../../../core/services/pos.service';
import { CompanyService } from '../../../../core/services/company.service';
import { BranchContextService } from '../../../../core/services/branch-context.service';
import { ReportingService } from '../../../../core/reporting/reporting.service';
import {
  FALLBACK_SHIFT_SUMMARY_TEMPLATE,
  ReportPrintService,
  resolveCurrencySymbol,
} from '../../../../core/reporting/report-print.service';
import { ShiftAuditDetailDto, OrderAuditSummaryDto, formatExpenseTypeLabel } from '../../../../core/models/finance.models';
import {
  ReportTemplate,
  SalesReceiptPrintData,
  formatCompactReceiptTemplateLabel,
} from '../../../../core/reporting/reporting.models';
import { exportToCsv } from '../../../../shared/utils/csv-exporter';
import { BadgeComponent, ShiftStatusBadgeComponent } from '../../../../shared/components/ui';

@Component({
  selector: 'app-shift-sales-detail-view',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    DecimalPipe,
    DatePipe,
    BadgeComponent,
    ShiftStatusBadgeComponent,
  ],
  templateUrl: './shift-sales-detail-view.component.html',
})
export class ShiftSalesDetailViewComponent implements OnInit {
  private readonly financeService = inject(FinanceService);
  private readonly reportingService = inject(ReportingService);
  private readonly reportPrintService = inject(ReportPrintService);
  private readonly posService = inject(PosService, { optional: true });
  private readonly companyService = inject(CompanyService, { optional: true });
  private readonly branchContextService = inject(BranchContextService, { optional: true });

  readonly shiftId = input.required<string>();
  readonly goBack = output<void>();

  readonly detail = signal<ShiftAuditDetailDto | null>(null);
  readonly isLoading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly feedbackMessage = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  readonly activeTab = signal<'orders' | 'expenses' | 'refunds'>('orders');
  readonly formatExpenseType = formatExpenseTypeLabel;

  // Filtros interactivos de ventas
  readonly searchQuery = signal<string>('');
  readonly paymentMethodFilter = signal<string>('ALL');
  readonly orderStatusFilter = signal<string>('ALL');

  // Selector rápido de formato de impresión
  readonly availableTemplates = signal<ReportTemplate[]>([]);
  readonly selectedPrintTemplateId = signal<string>('DEFAULT');
  readonly isPrinting = signal<boolean>(false);
  readonly localPrintCounts = signal<Record<string, number>>({});

  getEffectivePrintCount(order: OrderAuditSummaryDto): number {
    return this.localPrintCounts()[order.id] ?? order.receiptPrintCount ?? 0;
  }

  getCompactReceiptTemplateLabel(tpl: ReportTemplate): string {
    return formatCompactReceiptTemplateLabel(tpl, this.availableTemplates());
  }

  constructor() {
    effect(() => {
      const id = this.shiftId();
      if (id) {
        this.loadShiftDetail(id);
      }
    });
  }

  ngOnInit(): void {
    this.loadAvailableTemplates();
  }

  loadShiftDetail(id: string): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    this.financeService.getShiftAuditDetail(id).subscribe({
      next: (data) => {
        this.detail.set(data);
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
        this.errorMessage.set('Error al cargar la auditoría en profundidad de este turno.');
      },
    });
  }

  loadAvailableTemplates(): void {
    this.reportingService.getTemplates('POS', 'SALES_RECEIPT').subscribe({
      next: (list) => this.availableTemplates.set(list || []),
      error: () => this.availableTemplates.set([]),
    });
  }

  // Filtrado reactivo de ventas del turno
  readonly filteredOrders = computed<OrderAuditSummaryDto[]>(() => {
    const data = this.detail();
    if (!data) return [];

    let orders = data.orders || [];

    const q = this.searchQuery().trim().toLowerCase();
    if (q) {
      orders = orders.filter(
        (o) =>
          (o.ticketNumber && o.ticketNumber.toLowerCase().includes(q)) ||
          (o.customerName && o.customerName.toLowerCase().includes(q)) ||
          o.id.toLowerCase().includes(q)
      );
    }

    const pm = this.paymentMethodFilter();
    if (pm !== 'ALL') {
      orders = orders.filter((o) => o.paymentMethod === pm);
    }

    const st = this.orderStatusFilter();
    if (st !== 'ALL') {
      orders = orders.filter((o) => o.orderStatus === st);
    }

    return orders;
  });

  onBack(): void {
    this.goBack.emit();
  }

  // Reimpresión de comanda / nota de venta con selector de formato
  reprintOrder(order: OrderAuditSummaryDto): void {
    this.isPrinting.set(true);
    this.feedbackMessage.set(null);

    const targetTemplateId = this.selectedPrintTemplateId();
    const branchId = this.detail()?.shift.branchId;

    const prepareAndPrint = (tpl: ReportTemplate) => {
      const company = this.companyService?.printableCompany?.() ?? null;
      const activeBranch =
        typeof this.branchContextService?.activeBranch === 'function'
          ? this.branchContextService.activeBranch()
          : null;
      const branchMeta =
        activeBranch && activeBranch.id === branchId
          ? activeBranch
          : activeBranch || null;

      const printData: SalesReceiptPrintData = {
        brandName: company?.legalName || 'Tecton',
        companyName: company?.legalName,
        branchName: branchMeta?.name || ('Sucursal ' + (branchId ? branchId.substring(0, 8) : '')),
        company: {
          legalName: company?.legalName || 'Empresa',
          nit: company?.nitOrTaxId ?? null,
          logoUrl: company?.logoUrl ?? null,
        },
        branch: {
          name: branchMeta?.name || ('Sucursal ' + (branchId ? branchId.substring(0, 8) : '')),
          address: branchMeta?.address ?? null,
          phone: branchMeta?.phone ?? null,
          currency: branchMeta?.currency ?? 'BOB',
        },
        currency: resolveCurrencySymbol(branchMeta?.currency),
        ticketNumber: order.ticketNumber || order.id.substring(0, 8),
        issuedAt: order.createdAt ? new Date(order.createdAt).toLocaleString('es-BO') : '',
        cashierName: this.detail()?.shift.openedByName || 'Cajero',
        modalityLabel: order.orderType === 'TAKEOUT' ? 'Para Llevar' : order.orderType === 'DELIVERY' ? 'Delivery' : 'En Mesa',
        customerName: order.customerName || 'Consumidor Final',
        items: [
          {
            name: `Consumo Venta #${order.ticketNumber || order.id.substring(0, 8)}`,
            quantity: 1,
            unitPrice: order.totalAmount,
            total: order.totalAmount,
          },
        ],
        subtotal: order.totalAmount,
        total: order.totalAmount,
        paymentMethod: order.paymentMethod,
        receiptPrintCount: this.getEffectivePrintCount(order),
        isReprint: true,
      };

      this.reportPrintService
        .printReceipt(tpl, printData)
        .then(() => {
          this.isPrinting.set(false);
          const optimisticCount = this.getEffectivePrintCount(order) + 1;
          this.localPrintCounts.update((map) => ({ ...map, [order.id]: optimisticCount }));
          this.posService?.recordOrderPrint?.(order.id).subscribe({
            next: (updated) => {
              if (updated && typeof updated.receiptPrintCount === 'number') {
                this.localPrintCounts.update((map) => ({
                  ...map,
                  [order.id]: updated.receiptPrintCount!,
                }));
              }
            },
            error: () => {
              // Registro no bloqueante
            },
          });
          this.feedbackMessage.set({
            type: 'success',
            text: `Ticket #${order.ticketNumber} enviado a impresión (${tpl.name}).`,
          });
        })
        .catch(() => {
          this.isPrinting.set(false);
          this.feedbackMessage.set({
            type: 'error',
            text: 'Error al imprimir el ticket.',
          });
        });
    };

    if (targetTemplateId !== 'DEFAULT') {
      const found = this.availableTemplates().find((t) => t.id === targetTemplateId);
      if (found) {
        prepareAndPrint(found);
        return;
      }
    }

    // Resolver plantilla por defecto (sucursal -> empresa -> preset de sistema)
    this.reportingService.resolveTemplate('POS', 'SALES_RECEIPT', branchId).subscribe({
      next: (resolvedTpl) => prepareAndPrint(resolvedTpl),
      error: () => {
        this.isPrinting.set(false);
        this.feedbackMessage.set({
          type: 'error',
          text: 'No se pudo resolver la plantilla de impresión.',
        });
      },
    });
  }

  printShiftSummary(): void {
    const data = this.detail();
    if (!data) return;

    this.isPrinting.set(true);
    this.feedbackMessage.set(null);
    const branchId = data.shift.branchId;

    const executePrint = (tpl: ReportTemplate) => {
      const company = this.companyService?.printableCompany?.() ?? null;
      const activeBranch =
        typeof this.branchContextService?.activeBranch === 'function'
          ? this.branchContextService.activeBranch()
          : null;
      const printData = this.reportPrintService.buildShiftSummaryData(data.shift, {
        auditDetail: data,
        company,
        branch: activeBranch,
        cashierName: data.shift.openedByName,
      });

      this.reportPrintService
        .printDocument(
          tpl,
          printData as unknown as Record<string, unknown>,
          `Acta Turno #${printData.shiftCode}`
        )
        .then(() => {
          this.isPrinting.set(false);
          this.feedbackMessage.set({
            type: 'success',
            text: `Acta del turno #${printData.shiftCode} enviada a impresión (${tpl.name}).`,
          });
        })
        .catch(() => {
          this.isPrinting.set(false);
          this.feedbackMessage.set({
            type: 'error',
            text: 'Error al imprimir el acta de turno.',
          });
        });
    };

    this.reportingService.resolveTemplate('FINANCE', 'SHIFT_SUMMARY', branchId).subscribe({
      next: (tpl) => executePrint(tpl || FALLBACK_SHIFT_SUMMARY_TEMPLATE),
      error: () => executePrint(FALLBACK_SHIFT_SUMMARY_TEMPLATE),
    });
  }

  exportDetailCsv(): void {
    const data = this.detail();
    if (!data) return;

    const shiftRef = data.shift.id.substring(0, 8);
    const filename = `detalle_exhaustivo_turno_${shiftRef}.csv`;

    const headers = [
      'Tipo de Registro',
      'Ticket / ID',
      'Fecha / Hora',
      'Cliente / Concepto',
      'Medio de Pago / Categoría',
      'Monto (Bs.)',
      'Estado',
    ];

    const rows: (string | number | undefined | null)[][] = [];

    for (const order of data.orders) {
      rows.push([
        'VENTA',
        order.ticketNumber || order.id,
        order.createdAt,
        order.customerName || 'Consumidor Final',
        order.paymentMethod,
        order.totalAmount,
        order.orderStatus,
      ]);
    }

    for (const exp of data.expenses) {
      rows.push([
        'GASTO',
        exp.id.substring(0, 8),
        exp.expenseDate || exp.createdAt,
        exp.description,
        exp.expenseType,
        exp.amount,
        exp.approvalStatus,
      ]);
    }

    for (const ref of data.refunds) {
      rows.push([
        'DEVOLUCIÓN',
        ref.ticketNumber || ref.id,
        ref.createdAt,
        ref.cancellationReason || 'Cancelación',
        ref.paymentMethod,
        ref.totalAmount,
        'CANCELLED',
      ]);
    }

    exportToCsv(filename, headers, rows);
  }
}
