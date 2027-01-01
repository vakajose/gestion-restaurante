import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ShiftReviewComponent } from './shift-review.component';
import { FinanceService } from '../../../../core/services/finance.service';
import { CounterService } from '../../../../core/services/counter.service';
import { ReportingService } from '../../../../core/reporting/reporting.service';
import { ReportPrintService } from '../../../../core/reporting/report-print.service';
import { PosService } from '../../../../core/services/pos.service';
import { CashShiftDto, ShiftAuditDetailDto } from '../../../../core/models/finance.models';

const shift: CashShiftDto = {
  id: 'shift-123',
  tenantId: 'tenant-1',
  branchId: 'branch-1',
  openedBy: 'user-1',
  openedByName: 'Ana Rojas',
  status: 'IN_REVIEW',
  sharingMode: 'INDIVIDUAL',
  initialCash: 200,
  totalCashSales: 500,
  totalCardSales: 300,
  totalOtherSales: 180,
  totalCashExpenses: 50,
  totalCashRefunds: 10,
  expectedCash: 640,
  actualCash: 600,
  difference: -40,
  cashierNotes: 'Faltó cambio',
  openedAt: '2026-11-20T12:00:00Z',
  closedAt: '2026-11-20T18:00:00Z',
};

function detailOf(overrides: Partial<CashShiftDto> = {}): ShiftAuditDetailDto {
  return {
    shift: { ...shift, ...overrides },
    cashSales: 500,
    cardSales: 300,
    qrSales: 150,
    transferSales: 30,
    orders: [
      {
        id: 'order-1',
        ticketNumber: '101',
        paymentMethod: 'CASH',
        orderType: 'DINE_IN',
        totalAmount: 120,
        orderStatus: 'PAID',
        createdAt: '2026-11-20T13:00:00Z',
      },
    ],
    expenses: [
      {
        id: 'expense-1',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        expenseType: 'DAILY_OPERATIONAL',
        description: 'Compra de hielo',
        amount: 50,
        paidFromCashDrawer: true,
        approvalStatus: 'APPROVED',
        expenseDate: '2026-11-20',
        createdBy: 'user-1',
        createdAt: '2026-11-20T14:00:00Z',
      },
    ],
    refunds: [],
    history: [{ type: 'COUNT_CONFIRMED', actorName: 'Ana Rojas', occurredAt: '2026-11-20T18:00:00Z' }],
  };
}

describe('ShiftReviewComponent (TASK-1128)', () => {
  let fixture: ComponentFixture<ShiftReviewComponent>;
  let finance: Record<string, ReturnType<typeof vi.fn>>;
  let printing: Record<string, ReturnType<typeof vi.fn>>;
  let reporting: Record<string, ReturnType<typeof vi.fn>>;
  let counter: Record<string, ReturnType<typeof vi.fn>>;

  beforeEach(() => {
    finance = {
      getShiftAuditDetail: vi.fn().mockReturnValue(of(detailOf())),
      consolidateShift: vi.fn().mockReturnValue(of(shift)),
      returnShift: vi.fn().mockReturnValue(of(shift)),
      reopenShift: vi.fn().mockReturnValue(of(shift)),
      cancelClosing: vi.fn().mockReturnValue(of(shift)),
    };
    reporting = {
      getTemplates: vi.fn().mockReturnValue(of([])),
      resolveTemplate: vi.fn().mockReturnValue(of({ name: 'Acta' })),
    };
    printing = {
      buildShiftSummaryData: vi.fn().mockReturnValue({ shiftCode: 'S-1' }),
      printDocument: vi.fn().mockReturnValue(Promise.resolve()),
      printReceipt: vi.fn().mockReturnValue(Promise.resolve()),
    };
    const line = (code: string, difference: number) => ({
      itemId: code,
      code,
      name: `Producto ${code}`,
      unit: 'UND',
      openingQuantity: 10,
      openingDifference: null,
      countedQuantity: 10 + difference,
      zeroReason: null,
      expectedQuantity: 10,
      difference,
    });
    counter = {
      get: vi.fn().mockReturnValue(
        of({
          shiftId: 'shift-123',
          counterName: 'Mostrador',
          shiftStatus: 'IN_REVIEW',
          verifiedAt: '2026-11-20T12:05:00Z',
          lines: [line('AGUA', 0), line('SODA', -2)],
        })
      ),
    };
    TestBed.configureTestingModule({
      imports: [ShiftReviewComponent],
      providers: [
        { provide: FinanceService, useValue: finance },
        { provide: ReportingService, useValue: reporting },
        { provide: ReportPrintService, useValue: printing },
        { provide: PosService, useValue: { recordOrderPrint: vi.fn().mockReturnValue(of({})) } },
        { provide: CounterService, useValue: counter },
      ],
    });
  });

  function open(supervising = true): void {
    fixture = TestBed.createComponent(ShiftReviewComponent);
    fixture.componentRef.setInput('shiftId', 'shift-123');
    fixture.componentRef.setInput('supervising', supervising);
    fixture.detectChanges();
  }

  const query = <T extends HTMLElement = HTMLElement>(testId: string): T | null =>
    (fixture.nativeElement as HTMLElement).querySelector<T>(`[data-testid="${testId}"]`);
  const text = (testId: string): string => (query(testId)?.textContent ?? '').replace(/\s+/g, ' ').trim();

  function click(testId: string): void {
    query(testId)!.click();
    fixture.detectChanges();
  }

  function type(testId: string, value: string): void {
    const field = query<HTMLTextAreaElement>(testId)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  it('muestra el cuadre de caja con su diferencia y la nota del cajero, y avisa qué turno cargó', () => {
    const loaded = vi.fn();
    fixture = TestBed.createComponent(ShiftReviewComponent);
    fixture.componentRef.setInput('shiftId', 'shift-123');
    fixture.componentInstance.loaded.subscribe(loaded);
    fixture.detectChanges();

    const card = text('review-cash-card');
    expect(card).toContain('Faltan Bs. 40.00');
    expect(card).toMatch(/Fondo inicial\s*Bs\. 200\.00/);
    expect(card).toContain('Esperado Bs. 640.00');
    expect(card).toContain('Contado Bs. 600.00');
    expect(card).toContain('Faltó cambio');
    expect(text('review-sales-by-method')).toContain('QR Bs. 150.00');
    expect(text('review-sales-by-method')).toContain('Transferencia Bs. 30.00');
    expect(loaded).toHaveBeenCalledWith(expect.objectContaining({ id: 'shift-123' }));
  });

  const withCounter = { status: 'CONFIRMED' as const, verified: true, productsWithDifference: 1, cashierNotes: 'Se rompió una' };

  it('avisa qué ventas del turno no descontaron stock', () => {
    finance['getShiftAuditDetail'].mockReturnValue(of({
      ...detailOf(),
      stockIncidents: [
        { orderId: 'o1', ticketNumber: '101', products: '1 × Soda', status: 'NEEDS_ATTENTION', occurredAt: '2026-11-20T13:00:00Z' },
        { orderId: 'o2', ticketNumber: '102', products: '2 × Agua', status: 'RETRYING', occurredAt: '2026-11-20T13:05:00Z' },
      ],
    }));
    open();

    const warning = text('review-stock-incidents');
    expect(warning).toContain('2 ventas no descontaron stock');
    expect(warning).toMatch(/Ticket 101 · 1 × Soda\s*Requiere atención/);
    expect(warning).toMatch(/Ticket 102 · 2 × Agua\s*Reintentando/);
  });

  it('sin ventas pendientes de descontar no muestra el aviso', () => {
    open();
    expect(query('review-stock-incidents')).toBeNull();
  });

  it('muestra el cuadre del mostrador, primero lo que no cuadra', () => {
    finance['getShiftAuditDetail'].mockReturnValue(of(detailOf({ counter: withCounter })));
    open();

    const card = text('review-counter-card');
    expect(text('counter-summary')).toBe('1 producto(s) con diferencia');
    expect(card.indexOf('Producto SODA')).toBeLessThan(card.indexOf('Producto AGUA'));
    expect(text('counter-line-SODA')).toContain('-2');
    expect(card).toContain('Se rompió una');
  });

  it('un mostrador con diferencia exige la nota aunque la caja cuadre', () => {
    finance['getShiftAuditDetail'].mockReturnValue(of(detailOf({ difference: 0, counter: withCounter })));
    open();

    expect(query<HTMLButtonElement>('btn-consolidate-shift')!.disabled).toBe(true);
  });

  it('devuelve solo el mostrador', () => {
    finance['getShiftAuditDetail'].mockReturnValue(of(detailOf({ counter: withCounter })));
    open();

    click('btn-return-counter');
    type('input-review-reason', 'Cuenta las sodas');
    click('btn-confirm-reason');

    expect(finance['returnShift']).toHaveBeenCalledWith('shift-123', 'Cuenta las sodas', 'COUNTER');
  });

  it('con el mostrador ya devuelto todavía deja devolver la caja', () => {
    finance['getShiftAuditDetail'].mockReturnValue(
      of(detailOf({ status: 'RETURNED', counter: { ...withCounter, status: 'RETURNED', returnReason: 'Cuenta las sodas' } }))
    );
    open();

    expect(query('btn-return-shift')).not.toBeNull();
    expect(query('btn-return-counter')).toBeNull();
  });

  it('sin mostrador no muestra su cuadre', () => {
    open();

    expect(query('review-counter-card')).toBeNull();
    expect(counter['get']).not.toHaveBeenCalled();
  });

  it('con diferencia no consolida hasta que se escribe la nota', () => {
    open();
    const changed = vi.fn();
    fixture.componentInstance.changed.subscribe(changed);
    expect(query<HTMLButtonElement>('btn-consolidate-shift')!.disabled).toBe(true);

    type('input-consolidation-notes', 'Se descuenta del sueldo');
    click('btn-consolidate-shift');

    expect(finance['consolidateShift']).toHaveBeenCalledWith('shift-123', 'Se descuenta del sueldo');
    expect(changed).toHaveBeenCalled();
  });

  it('cuadrado consolida sin nota', () => {
    finance['getShiftAuditDetail'].mockReturnValue(of(detailOf({ difference: 0 })));
    open();

    click('btn-consolidate-shift');

    expect(finance['consolidateShift']).toHaveBeenCalledWith('shift-123', undefined);
  });

  it('devolver la caja abre un panel que exige el motivo', () => {
    open();
    click('btn-return-shift');
    expect(query<HTMLButtonElement>('btn-confirm-reason')!.disabled).toBe(true);

    type('input-review-reason', 'Cuenta otra vez las monedas');
    click('btn-confirm-reason');

    expect(finance['returnShift']).toHaveBeenCalledWith('shift-123', 'Cuenta otra vez las monedas');
  });

  it('reabre un turno consolidado con motivo', () => {
    finance['getShiftAuditDetail'].mockReturnValue(of(detailOf({ status: 'CONSOLIDATED' })));
    open();
    expect(query('btn-consolidate-shift')).toBeNull();

    click('btn-reopen-shift');
    type('input-review-reason', 'Apareció un comprobante');
    click('btn-confirm-reason');

    expect(finance['reopenShift']).toHaveBeenCalledWith('shift-123', 'Apareció un comprobante');
  });

  it('libera un cierre a medias indicando el motivo', () => {
    finance['getShiftAuditDetail'].mockReturnValue(
      of(detailOf({ status: 'CLOSING', actualCash: undefined, difference: undefined }))
    );
    open();

    click('btn-release-closing');
    type('input-review-reason', 'El cajero se fue');
    click('btn-confirm-reason');

    expect(finance['cancelClosing']).toHaveBeenCalledWith('shift-123', 'El cajero se fue');
  });

  it('el cajero ve su cuadre sin acciones de administrador', () => {
    open(false);

    expect(text('review-cash-card')).toContain('Faltó cambio');
    expect(query('btn-consolidate-shift')).toBeNull();
    expect(query('btn-return-shift')).toBeNull();
    expect(query('input-consolidation-notes')).toBeNull();
    expect(query('btn-print-shift-summary')).toBeTruthy();
  });

  it('muestra una lista del turno a la vez: ventas, gastos, devoluciones o historial', () => {
    open();
    expect(query('review-sales')).toBeTruthy();
    expect(query('review-expenses')).toBeNull();

    click('detail-chip-expenses');
    expect(text('review-expenses')).toContain('Compra de hielo');
    expect(query('review-sales')).toBeNull();

    click('detail-chip-refunds');
    expect(text('shift-refunds')).toContain('No hay devoluciones');

    click('detail-chip-history');
    expect(text('shift-history')).toContain('Conteo confirmado');
  });

  it('imprime el acta con la plantilla de resumen de turno', async () => {
    open();

    click('btn-print-shift-summary');
    await fixture.whenStable();

    expect(reporting['resolveTemplate']).toHaveBeenCalledWith('FINANCE', 'SHIFT_SUMMARY', 'branch-1');
    expect(printing['printDocument']).toHaveBeenCalled();
  });

  it('descarga el detalle del turno en CSV', () => {
    const download = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockReturnValue();
    open();

    click('btn-export-shift-detail');

    expect(download).toHaveBeenCalled();
    download.mockRestore();
  });

  it('si la consolidación falla, muestra el motivo del servidor', () => {
    finance['getShiftAuditDetail'].mockReturnValue(of(detailOf({ difference: 0 })));
    finance['consolidateShift'].mockReturnValue(
      throwError(() => ({ error: { detail: 'El turno ya fue consolidado.' } }))
    );
    open();

    click('btn-consolidate-shift');

    expect(text('review-feedback')).toContain('El turno ya fue consolidado.');
  });

  it('si no puede cargar el turno, lo dice', () => {
    finance['getShiftAuditDetail'].mockReturnValue(throwError(() => new Error('500')));
    open();

    expect(text('review-error')).toContain('No se pudo cargar el turno');
  });
});
