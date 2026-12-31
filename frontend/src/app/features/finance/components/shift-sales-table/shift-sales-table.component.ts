import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { OrderAuditSummaryDto } from '../../../../core/models/finance.models';
import { PosService } from '../../../../core/services/pos.service';
import { CompanyService } from '../../../../core/services/company.service';
import { BranchContextService } from '../../../../core/services/branch-context.service';
import { ReportingService } from '../../../../core/reporting/reporting.service';
import { ReportPrintService, resolveCurrencySymbol } from '../../../../core/reporting/report-print.service';
import {
  ReportTemplate,
  SalesReceiptPrintData,
  formatCompactReceiptTemplateLabel,
} from '../../../../core/reporting/reporting.models';
import {
  BadgeComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../../shared/components/ui';

const PAYMENT_LABELS: Record<string, string> = {
  CASH: 'Efectivo',
  CARD: 'Tarjeta',
  QR: 'QR',
  TRANSFER: 'Transferencia',
  MIXED: 'Mixto',
};

const ORDER_TYPE_LABELS: Record<string, string> = { TAKEOUT: 'Para llevar', DELIVERY: 'Delivery' };

/** Ventas de un turno: búsqueda, filtro por medio de pago y reimpresión del ticket. */
@Component({
  selector: 'app-shift-sales-table',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    BadgeComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
  ],
  host: { class: 'block' },
  template: `
    <div class="space-y-3" data-testid="review-sales">
      <div class="flex flex-wrap items-center gap-2 text-xs">
        <input
          type="search"
          data-testid="sales-search"
          aria-label="Buscar venta"
          placeholder="Buscar por número o cliente"
          [ngModel]="search()"
          (ngModelChange)="search.set($event)"
          class="w-full sm:w-64 py-1.5 px-3 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none"
        />
        <select
          data-testid="sales-payment-filter"
          aria-label="Medio de pago"
          [ngModel]="payment()"
          (ngModelChange)="payment.set($event)"
          class="py-1.5 px-2 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none"
        >
          <option value="ALL">Todos los medios</option>
          @for (method of paymentMethods; track method) {
            <option [value]="method">{{ paymentLabel(method) }}</option>
          }
        </select>
        @if (templates().length > 1) {
          <select
            data-testid="select-print-format"
            aria-label="Formato del ticket"
            [ngModel]="templateId()"
            (ngModelChange)="templateId.set($event)"
            class="sm:ml-auto py-1.5 px-2 rounded-md bg-surface text-link border border-border focus:border-primary focus:outline-none"
          >
            <option value="DEFAULT">Ticket por defecto</option>
            @for (template of templates(); track template.id) {
              <option [value]="template.id">{{ templateLabel(template) }}</option>
            }
          </select>
        }
      </div>

      @if (printError()) {
        <p role="alert" class="text-xs text-error">{{ printError() }}</p>
      }

      @if (filtered().length === 0) {
        <p class="py-8 text-center text-xs text-bodytext">
          {{ orders().length === 0 ? 'No hay ventas en este turno.' : 'Ninguna venta coincide con la búsqueda.' }}
        </p>
      } @else {
        <div class="rounded-md border border-border">
          <table appStackedRows class="w-full text-left text-xs text-link">
            <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext uppercase tracking-wider">
              <tr>
                <th class="py-2.5 px-3">Hora</th>
                <th class="py-2.5 px-3">Venta</th>
                <th class="py-2.5 px-3">Cliente</th>
                <th class="py-2.5 px-3">Medio de pago</th>
                <th class="py-2.5 px-3 text-right">Total</th>
                <th class="py-2.5 px-3 text-right">Ticket</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border">
              @for (order of visible(); track order.id) {
                <tr role="row" data-testid="review-sale-row">
                  <td appStackedCell="meta" class="py-2.5 px-3">{{ order.createdAt | date: 'HH:mm' }}</td>
                  <td appStackedCell="title" class="py-2.5 px-3 font-mono font-bold">
                    #{{ number(order) }}
                    @if (order.orderStatus === 'CANCELLED') {
                      <app-badge color="error" size="sm">Anulada</app-badge>
                    }
                  </td>
                  <td appStackedCell="value" stackedLabel="Cliente" class="py-2.5 px-3">
                    {{ order.customerName || 'Consumidor Final' }}
                    @if (orderTypes[order.orderType]; as type) {
                      <span class="text-bodytext">· {{ type }}</span>
                    }
                  </td>
                  <td appStackedCell="value" stackedLabel="Medio de pago" class="py-2.5 px-3">
                    {{ paymentLabel(order.paymentMethod) }}
                    @if ((order.payments?.length ?? 0) > 1) {
                      @for (part of order.payments; track part.paymentMethod) {
                        <span class="block text-[11px] text-bodytext font-mono">
                          {{ paymentLabel(part.paymentMethod) }} Bs. {{ part.amount | number: '1.2-2' }}
                        </span>
                      }
                    }
                  </td>
                  <td appStackedCell="status" class="py-2.5 px-3 text-right font-mono font-bold">
                    Bs. {{ order.totalAmount | number: '1.2-2' }}
                  </td>
                  <td appStackedCell="action" class="py-2.5 px-3 text-right whitespace-nowrap">
                    <span
                      data-testid="finance-order-print-count"
                      [class]="printCount(order) >= 2 ? 'mr-2 px-1.5 py-0.5 rounded-full font-bold bg-lightwarning text-link' : 'mr-2 text-bodytext'"
                      [title]="'Impresiones registradas: ' + printCount(order)"
                    >
                      {{ printCount(order) }}×
                    </span>
                    <button
                      type="button"
                      [attr.data-testid]="'btn-reprint-' + number(order)"
                      [disabled]="printing()"
                      (click)="reprint(order)"
                      class="text-primary font-semibold hover:underline disabled:opacity-50 cursor-pointer"
                    >
                      Reimprimir
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
          <app-table-pagination
            testId="review-sales-pagination"
            itemLabel="ventas"
            [pageSizeOptions]="[5, 10, 20]"
            [page]="page()"
            [pageSize]="pageSize()"
            [totalItems]="filtered().length"
            (pageChange)="page.set($event)"
            (pageSizeChange)="pageSize.set($event)"
          ></app-table-pagination>
        </div>
      }
    </div>
  `,
})
export class ShiftSalesTableComponent {
  private readonly reportingService = inject(ReportingService);
  private readonly reportPrintService = inject(ReportPrintService);
  private readonly posService = inject(PosService);
  private readonly companyService = inject(CompanyService, { optional: true });
  private readonly branchContextService = inject(BranchContextService, { optional: true });

  readonly orders = input.required<OrderAuditSummaryDto[]>();
  readonly branchId = input.required<string>();
  readonly cashierName = input<string | undefined>();

  readonly paymentMethods = Object.keys(PAYMENT_LABELS);
  readonly orderTypes = ORDER_TYPE_LABELS;

  readonly search = signal('');
  readonly payment = signal('ALL');
  readonly templates = signal<ReportTemplate[]>([]);
  readonly templateId = signal('DEFAULT');
  readonly printing = signal(false);
  readonly printError = signal('');
  private readonly printed = signal<Record<string, number>>({});

  readonly filtered = computed(() => {
    const query = this.search().trim().toLowerCase();
    const payment = this.payment();
    return this.orders().filter(
      (order) =>
        (payment === 'ALL' || order.paymentMethod === payment) &&
        (!query ||
          this.number(order).toLowerCase().includes(query) ||
          (order.customerName ?? '').toLowerCase().includes(query))
    );
  });

  readonly pageSize = signal(5);
  /** Vuelve a la primera página al cambiar la lista, la búsqueda o el tamaño. */
  readonly page = linkedSignal({ source: () => [this.filtered(), this.pageSize()], computation: () => 0 });
  readonly visible = computed(() => {
    const start = this.page() * this.pageSize();
    return this.filtered().slice(start, start + this.pageSize());
  });

  constructor() {
    this.reportingService.getTemplates('POS', 'SALES_RECEIPT').subscribe({
      next: (templates) => this.templates.set(templates ?? []),
      error: () => this.templates.set([]),
    });
  }

  number(order: OrderAuditSummaryDto): string {
    return order.ticketNumber || order.id.substring(0, 8);
  }

  paymentLabel(method: string): string {
    return PAYMENT_LABELS[method] ?? method;
  }

  templateLabel(template: ReportTemplate): string {
    return formatCompactReceiptTemplateLabel(template, this.templates());
  }

  printCount(order: OrderAuditSummaryDto): number {
    return this.printed()[order.id] ?? order.receiptPrintCount ?? 0;
  }

  reprint(order: OrderAuditSummaryDto): void {
    this.printing.set(true);
    this.printError.set('');

    const chosen = this.templates().find((template) => template.id === this.templateId());
    if (chosen) {
      this.print(chosen, order);
      return;
    }
    this.reportingService.resolveTemplate('POS', 'SALES_RECEIPT', this.branchId()).subscribe({
      next: (template) => this.print(template, order),
      error: () => this.failPrint('No se pudo resolver la plantilla de impresión.'),
    });
  }

  private print(template: ReportTemplate, order: OrderAuditSummaryDto): void {
    this.reportPrintService
      .printReceipt(template, this.receiptOf(order))
      .then(() => {
        this.printing.set(false);
        this.setPrintCount(order.id, this.printCount(order) + 1);
        // El registro de la copia no bloquea la impresión.
        this.posService.recordOrderPrint(order.id).subscribe({
          next: (updated) => {
            if (typeof updated?.receiptPrintCount === 'number') {
              this.setPrintCount(order.id, updated.receiptPrintCount);
            }
          },
          error: () => undefined,
        });
      })
      .catch(() => this.failPrint('Error al imprimir el ticket.'));
  }

  private failPrint(message: string): void {
    this.printing.set(false);
    this.printError.set(message);
  }

  private setPrintCount(orderId: string, count: number): void {
    this.printed.update((counts) => ({ ...counts, [orderId]: count }));
  }

  private receiptOf(order: OrderAuditSummaryDto): SalesReceiptPrintData {
    const company = this.companyService?.printableCompany?.() ?? null;
    const branch = this.branchContextService?.activeBranch?.() ?? null;
    const branchName = branch?.name || 'Sucursal ' + this.branchId().substring(0, 8);
    return {
      brandName: company?.legalName || 'Tecton',
      companyName: company?.legalName,
      branchName,
      company: {
        legalName: company?.legalName || 'Empresa',
        nit: company?.nitOrTaxId ?? null,
        logoUrl: company?.logoUrl ?? null,
      },
      branch: {
        name: branchName,
        address: branch?.address ?? null,
        phone: branch?.phone ?? null,
        currency: branch?.currency ?? 'BOB',
      },
      currency: resolveCurrencySymbol(branch?.currency),
      ticketNumber: this.number(order),
      issuedAt: order.createdAt ? new Date(order.createdAt).toLocaleString('es-BO') : '',
      cashierName: this.cashierName() || 'Cajero',
      modalityLabel: ORDER_TYPE_LABELS[order.orderType] ?? 'En Mesa',
      customerName: order.customerName || 'Consumidor Final',
      items: [
        {
          name: `Consumo Venta #${this.number(order)}`,
          quantity: 1,
          unitPrice: order.totalAmount,
          total: order.totalAmount,
        },
      ],
      subtotal: order.totalAmount,
      total: order.totalAmount,
      paymentMethod: order.paymentMethod,
      receiptPrintCount: this.printCount(order),
      isReprint: true,
    };
  }
}
