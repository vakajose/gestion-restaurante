import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ShiftSalesTableComponent } from './shift-sales-table.component';
import { ReportingService } from '../../../../core/reporting/reporting.service';
import { ReportPrintService } from '../../../../core/reporting/report-print.service';
import { PosService } from '../../../../core/services/pos.service';
import { OrderAuditSummaryDto } from '../../../../core/models/finance.models';

const sale = (number: number, overrides: Partial<OrderAuditSummaryDto> = {}): OrderAuditSummaryDto => ({
  id: `order-${number}`,
  ticketNumber: String(100 + number),
  customerName: `Cliente ${number}`,
  paymentMethod: 'CASH',
  orderType: 'DINE_IN',
  totalAmount: 10 * number,
  orderStatus: 'PAID',
  createdAt: '2026-11-20T13:00:00Z',
  ...overrides,
});

const sales: OrderAuditSummaryDto[] = [
  sale(1, {
    paymentMethod: 'MIXED',
    payments: [
      { paymentMethod: 'QR', amount: 6 },
      { paymentMethod: 'TRANSFER', amount: 4 },
    ],
  }),
  sale(2),
  sale(3, { orderStatus: 'CANCELLED' }),
  sale(4),
  sale(5),
  sale(6),
];

describe('ShiftSalesTableComponent (TASK-1128)', () => {
  let fixture: ComponentFixture<ShiftSalesTableComponent>;
  let printing: { printReceipt: ReturnType<typeof vi.fn> };
  let reporting: { getTemplates: ReturnType<typeof vi.fn>; resolveTemplate: ReturnType<typeof vi.fn> };
  let pos: { recordOrderPrint: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    printing = { printReceipt: vi.fn().mockReturnValue(Promise.resolve()) };
    reporting = {
      getTemplates: vi.fn().mockReturnValue(of([])),
      resolveTemplate: vi.fn().mockReturnValue(of({ name: 'Ticket' })),
    };
    pos = { recordOrderPrint: vi.fn().mockReturnValue(of({ receiptPrintCount: 2 })) };
    TestBed.configureTestingModule({
      imports: [ShiftSalesTableComponent],
      providers: [
        { provide: ReportingService, useValue: reporting },
        { provide: ReportPrintService, useValue: printing },
        { provide: PosService, useValue: pos },
      ],
    });
    fixture = TestBed.createComponent(ShiftSalesTableComponent);
    fixture.componentRef.setInput('orders', sales);
    fixture.componentRef.setInput('branchId', 'branch-1');
    fixture.componentRef.setInput('cashierName', 'Ana Rojas');
    fixture.detectChanges();
  });

  const root = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const rows = (): string[] =>
    Array.from(root().querySelectorAll('[data-testid="review-sale-row"]')).map((row) =>
      (row.textContent ?? '').replace(/\s+/g, ' ').trim()
    );

  function set(testId: string, value: string, event: string): void {
    const field = root().querySelector(`[data-testid="${testId}"]`) as HTMLInputElement;
    field.value = value;
    field.dispatchEvent(new Event(event));
    fixture.detectChanges();
  }

  it('lista las ventas de cinco en cinco con el detalle del pago mixto y las anuladas marcadas', () => {
    expect(rows()).toHaveLength(5);
    expect(rows()[0]).toContain('#101');
    expect(rows()[0]).toContain('Mixto');
    expect(rows()[0]).toContain('QR Bs. 6.00');
    expect(rows()[0]).toContain('Transferencia Bs. 4.00');
    expect(rows()[2]).toContain('Anulada');
  });

  it('busca por número de venta o cliente y filtra por medio de pago', () => {
    set('sales-search', 'cliente 4', 'input');
    expect(rows()).toHaveLength(1);
    expect(rows()[0]).toContain('#104');

    set('sales-search', '', 'input');
    set('sales-payment-filter', 'MIXED', 'change');
    expect(rows()).toHaveLength(1);
    expect(rows()[0]).toContain('#101');
  });

  it('reimprime el ticket, registra la impresión y resalta las copias repetidas', async () => {
    (root().querySelector('[data-testid="btn-reprint-102"]') as HTMLButtonElement).click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(reporting.resolveTemplate).toHaveBeenCalledWith('POS', 'SALES_RECEIPT', 'branch-1');
    expect(printing.printReceipt).toHaveBeenCalledWith(
      expect.anything(),
      expect.objectContaining({ ticketNumber: '102', cashierName: 'Ana Rojas', isReprint: true })
    );
    expect(pos.recordOrderPrint).toHaveBeenCalledWith('order-2');
    const count = root().querySelectorAll('[data-testid="finance-order-print-count"]')[1];
    expect(count.textContent).toContain('2');
    expect(count.className).toContain('bg-lightwarning');
  });
});
