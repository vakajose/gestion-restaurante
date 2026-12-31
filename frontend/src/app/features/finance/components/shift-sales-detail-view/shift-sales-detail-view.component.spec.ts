import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ShiftSalesDetailViewComponent } from './shift-sales-detail-view.component';
import { FinanceService } from '../../../../core/services/finance.service';
import { ReportingService } from '../../../../core/reporting/reporting.service';
import { ReportPrintService } from '../../../../core/reporting/report-print.service';
import { PosService } from '../../../../core/services/pos.service';
import { ShiftAuditDetailDto } from '../../../../core/models/finance.models';
import { ReportTemplate } from '../../../../core/reporting/reporting.models';

describe('ShiftSalesDetailViewComponent', () => {
  let component: ShiftSalesDetailViewComponent;
  let fixture: ComponentFixture<ShiftSalesDetailViewComponent>;
  let mockFinanceService: {
    getShiftAuditDetail: ReturnType<typeof vi.fn>;
  };
  let mockReportingService: {
    getTemplates: ReturnType<typeof vi.fn>;
    resolveTemplate: ReturnType<typeof vi.fn>;
  };
  let mockReportPrintService: {
    printReceipt: ReturnType<typeof vi.fn>;
    buildShiftSummaryData: ReturnType<typeof vi.fn>;
    printDocument: ReturnType<typeof vi.fn>;
  };
  let mockPosService: {
    recordOrderPrint: ReturnType<typeof vi.fn>;
  };

  const mockDetail: ShiftAuditDetailDto = {
    history: [],
    shift: {
      id: 'shift-123',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      openedBy: 'user-1',
      openedByName: 'Cajero Carlos',
      status: 'IN_REVIEW',
      initialCash: 200,
      totalCashSales: 500,
      totalCardSales: 300,
      totalOtherSales: 150,
      totalCashExpenses: 50,
      totalCashRefunds: 0,
      expectedCash: 650,
      actualCash: 650,
      difference: 0,
      openedAt: '2026-11-20T10:00:00Z',
      closedAt: '2026-11-20T18:00:00Z',
    },
    cashSales: 500,
    cardSales: 300,
    qrSales: 150,
    transferSales: 30,
    orders: [
      {
        id: 'order-1',
        ticketNumber: '101',
        customerName: 'Ana López',
        paymentMethod: 'CASH',
        orderType: 'DINE_IN',
        totalAmount: 120.0,
        orderStatus: 'PAID',
        createdAt: '2026-11-20T11:00:00Z',
      },
      {
        id: 'order-2',
        ticketNumber: '102',
        customerName: 'Pedro Gómez',
        paymentMethod: 'MIXED',
        payments: [
          { paymentMethod: 'QR', amount: 50.0 },
          { paymentMethod: 'TRANSFER', amount: 30.0 },
        ],
        orderType: 'TAKEOUT',
        totalAmount: 80.0,
        orderStatus: 'PAID',
        createdAt: '2026-11-20T12:00:00Z',
      },
    ],
    expenses: [],
    refunds: [],
  };

  const mockTemplate: ReportTemplate = {
    id: 'tpl-1',
    code: 'POS_RECEIPT_80MM_MINIMAL',
    name: 'Ticket POS 80mm Compacto',
    moduleCode: 'POS',
    reportType: 'SALES_RECEIPT',
    paperFormat: 'ROLL_80MM',
    stylePreset: 'MINIMALIST',
    htmlTemplate: '<div>Ticket</div>',
    cssStyles: '',
    isSystemPreset: true,
    isActive: true,
  };

  beforeEach(async () => {
    mockFinanceService = {
      getShiftAuditDetail: vi.fn().mockReturnValue(of(mockDetail)),
    };

    mockReportingService = {
      getTemplates: vi.fn().mockReturnValue(of([mockTemplate])),
      resolveTemplate: vi.fn().mockReturnValue(of(mockTemplate)),
    };

    mockReportPrintService = {
      printReceipt: vi.fn().mockReturnValue(Promise.resolve()),
      buildShiftSummaryData: vi.fn().mockReturnValue({
        shiftCode: 'SHIFT-12',
        expectedCashFormatted: '650.00',
      }),
      printDocument: vi.fn().mockReturnValue(Promise.resolve()),
    };

    mockPosService = {
      recordOrderPrint: vi.fn().mockReturnValue(of({ id: 'order-1', receiptPrintCount: 2 })),
    };

    await TestBed.configureTestingModule({
      imports: [ShiftSalesDetailViewComponent],
      providers: [
        { provide: FinanceService, useValue: mockFinanceService },
        { provide: ReportingService, useValue: mockReportingService },
        { provide: ReportPrintService, useValue: mockReportPrintService },
        { provide: PosService, useValue: mockPosService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ShiftSalesDetailViewComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('shiftId', 'shift-123');
    fixture.detectChanges();
  });

  it('debe crearse y cargar el detalle exhaustivo del turno', () => {
    expect(component).toBeTruthy();
    expect(mockFinanceService.getShiftAuditDetail).toHaveBeenCalledWith('shift-123');
    expect(component.detail()?.shift.id).toBe('shift-123');
    expect(component.filteredOrders().length).toBe(2);
  });

  it('debe filtrar comandas por término de búsqueda', () => {
    component.searchQuery.set('Pedro');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('102');
  });

  it('debe emitir goBack cuando se hace click en Volver a Finanzas', () => {
    const backSpy = vi.fn();
    component.goBack.subscribe(backSpy);

    component.onBack();
    expect(backSpy).toHaveBeenCalled();
  });

  it('debe invocar la reimpresión con ReportPrintService', async () => {
    const orderToPrint = mockDetail.orders[0];
    component.reprintOrder(orderToPrint);

    expect(mockReportingService.resolveTemplate).toHaveBeenCalledWith('POS', 'SALES_RECEIPT', 'branch-1');
    // Esperar resolución de promesa
    await Promise.resolve();
    expect(mockReportPrintService.printReceipt).toHaveBeenCalled();
  });

  it('debe mostrar QR y Transferencia diferenciados y el desglose de órdenes MIXED (TASK-1002)', () => {
    const rootText = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(rootText).toContain('150.00');
    expect(rootText).toContain('30.00');
    expect(rootText).toContain('QR');
    expect(rootText).toContain('50.00');
  });

  it('debe registrar impresiones vía PosService.recordOrderPrint y resaltar en ámbar cuando el contador >= 2 (TASK-1019)', async () => {
    const orderToPrint = { ...mockDetail.orders[0], receiptPrintCount: 1 };
    component.detail.set({
      ...mockDetail,
      orders: [orderToPrint, mockDetail.orders[1]],
    });
    fixture.detectChanges();

    component.reprintOrder(orderToPrint);
    await Promise.resolve();
    await Promise.resolve();
    fixture.detectChanges();

    expect(mockPosService.recordOrderPrint).toHaveBeenCalledWith('order-1');
    const badge = fixture.nativeElement.querySelector('[data-testid="finance-order-print-count"]') as HTMLElement;
    expect(badge).toBeTruthy();
    expect(badge.textContent).toContain('2');
    expect(badge.className).toContain('bg-amber-100');
  });

  it('debe imprimir el Acta de Turno usando FINANCE / SHIFT_SUMMARY y ReportPrintService.printDocument (TASK-1020)', async () => {
    const printBtn = fixture.nativeElement.querySelector('[data-testid="btn-print-shift-summary"]') as HTMLButtonElement | null;
    expect(printBtn).toBeTruthy();

    component.printShiftSummary();
    await Promise.resolve();

    expect(mockReportingService.resolveTemplate).toHaveBeenCalledWith('FINANCE', 'SHIFT_SUMMARY', 'branch-1');
    expect(mockReportPrintService.printDocument).toHaveBeenCalled();
  });
});
