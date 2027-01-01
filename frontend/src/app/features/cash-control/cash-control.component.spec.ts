import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, expect, it, beforeEach } from 'vitest';
import { of, throwError } from 'rxjs';

import { CashControlComponent } from './cash-control.component';
import { CounterService } from '../../core/services/counter.service';
import { FinanceService } from '../../core/services/finance.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { CashShiftDto, ExpenseDto, ShiftAuthorizationDto } from '../../core/models/finance.models';
import { OrderDto } from '../../core/models/pos.models';
import { CancellationDraft } from './components/cancel-sale-drawer.component';

describe('CashControlComponent', () => {
  let component: CashControlComponent;
  let fixture: ComponentFixture<CashControlComponent>;
  let financeService: FinanceService;

  const mockShift: CashShiftDto = {
    id: 'shift-100',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    openedBy: 'cajero-1',
    openedByName: 'cajero1',
    openedAt: '2026-10-30T10:00:00Z',
    initialCash: 200,
    totalCashSales: 350,
    totalCardSales: 120,
    totalOtherSales: 80,
    totalCashExpenses: 50,
    expectedCash: 500, // 200 + 350 - 50 = 500
    status: 'OPEN',
  };

  const mockOrders: OrderDto[] = [
    {
      id: 'ord-1',
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      cashierId: 'cajero1',
      ticketNumber: '1001',
      orderStatus: 'COMPLETED',
      paymentMethod: 'CASH',
      orderType: 'DINE_IN',
      totalAmount: 150,
      createdAt: '2026-10-30T10:15:00Z',
      items: [
        {
          dishId: 'd-1',
          dishName: 'Hamburguesa Doble',
          quantity: 2,
          unitPrice: 75,
          subtotal: 150,
        },
      ],
    },
    {
      id: 'ord-2',
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      cashierId: 'cajero2',
      ticketNumber: '1002',
      orderStatus: 'COMPLETED',
      paymentMethod: 'CARD',
      orderType: 'TAKEOUT',
      totalAmount: 120,
      createdAt: '2026-10-30T10:30:00Z',
      items: [
        {
          dishId: 'd-2',
          dishName: 'Pizza Mediana',
          quantity: 1,
          unitPrice: 120,
          subtotal: 120,
        },
      ],
    },
    {
      id: 'ord-3',
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      cashierId: 'cajero1',
      ticketNumber: '1003',
      orderStatus: 'COMPLETED',
      paymentMethod: 'QR',
      orderType: 'DELIVERY',
      deliveryAddress: 'Av. Arce 123',
      deliveryFee: 10,
      totalAmount: 80,
      createdAt: '2026-10-30T11:00:00Z',
      items: [
        {
          dishId: 'd-3',
          dishName: 'Refresco y Porción de Papas',
          quantity: 2,
          unitPrice: 40,
          subtotal: 80,
        },
      ],
    },
  ];

  const mockExpenses: ExpenseDto[] = [
    {
      id: 'exp-1',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      expenseType: 'DAILY_OPERATIONAL',
      description: 'Hielo bolsa grande',
      amount: 20,
      paidFromCashDrawer: true,
      approvalStatus: 'PENDING_APPROVAL',
      expenseDate: '2026-10-30',
      createdBy: 'cajero1',
      createdAt: '2026-10-30T10:45:00Z',
    },
    {
      id: 'exp-2',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      expenseType: 'DAILY_OPERATIONAL',
      description: 'Servilletas y cubiertos',
      amount: 30,
      paidFromCashDrawer: true,
      approvalStatus: 'APPROVED',
      expenseDate: '2026-10-30',
      createdBy: 'admin',
      createdAt: '2026-10-30T10:20:00Z',
    },
  ];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CashControlComponent],
      providers: [
        provideRouter([]),
        FinanceService,
        AuthService,
        NotificationService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    const authService = TestBed.inject(AuthService);
    authService.currentUser.set({
      id: 'cajero-1',
      username: 'cajero1',
      email: 'cajero1@restaurant.com',
      role: 'CASHIER',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
    });

    financeService = TestBed.inject(FinanceService);

    // Mock métodos reactivos de FinanceService
    financeService.loadCurrentShift = () => {
      financeService.currentShift.set(mockShift);
      return of(mockShift);
    };
    financeService.loadActiveShifts = () => {
      financeService.activeShifts.set([mockShift]);
      return of([mockShift]);
    };
    financeService.loadExpenses = () => {
      financeService.expenses.set(mockExpenses);
      return of(mockExpenses);
    };
    financeService.loadShiftOrders = () => {
      financeService.shiftOrders.set(mockOrders);
      return of(mockOrders);
    };
    financeService.loadAuthorizations = () => {
      financeService.authorizations.set([]);
      return of([]);
    };

    fixture = TestBed.createComponent(CashControlComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe crearse correctamente e inicializar el turno activo y comandas', () => {
    expect(component).toBeTruthy();
    expect(component.hasActiveShift()).toBe(true);
    expect(component.filteredOrders().length).toBe(3);
    expect(financeService.expectedDrawerCash()).toBe(500);
  });

  it('debe filtrar comandas por cajero', () => {
    component.filterCashier.set('cajero1');
    expect(component.filteredOrders().length).toBe(2);

    component.filterCashier.set('cajero2');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('1002');

    component.filterCashier.set('ALL');
    expect(component.filteredOrders().length).toBe(3);
  });

  it('debe filtrar comandas por método de pago', () => {
    component.filterPaymentMethod.set('CASH');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('1001');

    component.filterPaymentMethod.set('CARD');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('1002');

    component.filterPaymentMethod.set('QR');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('1003');

    component.filterPaymentMethod.set('ALL');
    expect(component.filteredOrders().length).toBe(3);
  });

  it('debe filtrar comandas por modalidad de servicio (TASK-505)', () => {
    component.filterOrderType.set('TAKEOUT');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('1002');

    component.filterOrderType.set('DELIVERY');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('1003');

    component.filterOrderType.set('DINE_IN');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].ticketNumber).toBe('1001');

    component.filterOrderType.set('ALL');
    expect(component.filteredOrders().length).toBe(3);
  });

  it('debe filtrar comandas por búsqueda de ticket', () => {
    component.searchQuery.set('1003');
    expect(component.filteredOrders().length).toBe(1);
    expect(component.filteredOrders()[0].id).toBe('ord-3');

    component.searchQuery.set('inexistente');
    expect(component.filteredOrders().length).toBe(0);
  });

  it('debe abrir y cerrar el modal de detalle de comanda', () => {
    expect(component.isDetailModalOpen()).toBe(false);
    expect(component.selectedOrder()).toBeNull();

    component.viewOrderDetail(mockOrders[0]);
    expect(component.isDetailModalOpen()).toBe(true);
    expect(component.selectedOrder()?.ticketNumber).toBe('1001');

    component.closeDetailModal();
    expect(component.isDetailModalOpen()).toBe(false);
    expect(component.selectedOrder()).toBeNull();
  });

  it('una nueva solicitud de gasto abre su formulario y la de anulación lleva a las ventas', () => {
    component.openPanel('new-request');
    component.pickSaleToCancel();

    expect(component.panel()).toBeNull();
    expect(component.activeTab()).toBe('orders');
  });

  it('pide una extracción con los datos del turno y muestra las autorizaciones', () => {
    const request = vi
      .spyOn(component.financeService, 'createAuthorization')
      .mockReturnValue(of({} as ShiftAuthorizationDto));
    financeService.currentShift.set(mockShift);
    financeService.activeShifts.set([mockShift]);

    component.requestExtraction({
      payload: { sourceWarehouseId: 'store-1', lines: [{ itemId: 'item-1', quantity: 5 }] },
      justification: '',
    });

    expect(request).toHaveBeenCalledWith({
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      requestType: 'WAREHOUSE_EXTRACTION',
      justification: undefined,
      payload: { sourceWarehouseId: 'store-1', lines: [{ itemId: 'item-1', quantity: 5 }] },
    });
    expect(component.activeTab()).toBe('authorizations');
  });

  const cashDraft: CancellationDraft = {
    reason: 'CUSTOMER_RETRACTED',
    notes: 'Error en mesa',
    refundMethod: 'CASH',
    wasPrepared: false,
    stockDisposition: 'RESTOCK',
  };

  const authorization = (changes: Partial<ShiftAuthorizationDto>): ShiftAuthorizationDto => ({
    id: 'auth-99',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    requestType: 'ORDER_CANCELLATION',
    referenceId: 'ord-1',
    requestedBy: 'cajero-1',
    amount: 150,
    status: 'PENDING',
    createdAt: '2026-11-08T01:00:00Z',
    ...changes,
  });

  const spyCancel = () =>
    vi.spyOn(component.posService, 'cancelOrder').mockReturnValue(of({ ...mockOrders[0], orderStatus: 'CANCELLED' }));

  it('solicita la anulación con lo que necesita quien autoriza, sin códigos en inglés (TASK-1128)', () => {
    const cancelSpy = spyCancel();
    const authSpy = vi
      .spyOn(component.financeService, 'createAuthorization')
      .mockReturnValue(of(authorization({})));

    component.openCancellation(mockOrders[0]);
    component.confirmCancellation(cashDraft);

    expect(authSpy).toHaveBeenCalledWith({
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      requestType: 'ORDER_CANCELLATION',
      referenceId: 'ord-1',
      amount: 150,
      justification: 'Anulación de la venta #1001: Desistimiento del cliente. Error en mesa',
      payload: {
        ticketNumber: '1001',
        reason: 'CUSTOMER_RETRACTED',
        notes: 'Error en mesa',
        refundMethod: 'CASH',
        wasPrepared: false,
        stockDisposition: 'RESTOCK',
      },
    });
    expect(cancelSpy).not.toHaveBeenCalled();
    expect(component.orderToCancel()).toBeNull();
  });

  it('quien se autoriza solo anula directo con el origen que eligió (TASK-1128)', () => {
    const cancelSpy = spyCancel();
    vi.spyOn(component.financeService, 'selfAuthorization').mockReturnValue(of(true));

    component.openCancellation(mockOrders[2]);
    component.confirmCancellation({ ...cashDraft, refundMethod: 'DIGITAL', refundSource: 'EXTERNAL' });

    expect(cancelSpy).toHaveBeenCalledWith('ord-3', {
      cancellationReason: 'CUSTOMER_RETRACTED',
      cancellationNotes: 'Error en mesa',
      refundMethod: 'DIGITAL',
      refundSource: 'EXTERNAL',
      wasPrepared: false,
      authorizationRequestId: undefined,
    });
  });

  it('al autorizar con PIN una anulación la venta se anula en el acto (TASK-1128)', () => {
    const cancelSpy = spyCancel();
    const pending = authorization({
      payload: { ticketNumber: '1001', reason: 'DUPLICATE_ORDER', refundMethod: 'CASH', stockDisposition: 'RESTOCK' },
    });
    vi.spyOn(component.financeService, 'approveAuthorizationWithPin').mockReturnValue(
      of({ ...pending, status: 'APPROVED' })
    );
    component.financeService.authorizations.set([pending]);

    component.onCashierRequestPin('auth-99');
    component.confirmAuthorizeWithPin({ pin: '9876' });

    expect(cancelSpy).toHaveBeenCalledWith('ord-1', expect.objectContaining({
      cancellationReason: 'DUPLICATE_ORDER',
      refundMethod: 'CASH',
      authorizationRequestId: 'auth-99',
    }));
  });

  it('debe alternar a pestaña de autorizaciones de turno', () => {
    component.activeTab.set('authorizations');
    expect(component.activeTab()).toBe('authorizations');
  });

  it('debe enviar cancellationPolicy y stockDisposition cuando el perfil vertical usa RESTOCK_OR_DAMAGE (TASK-802)', () => {
    const cancelSpy = spyCancel();
    vi.spyOn(component.financeService, 'selfAuthorization').mockReturnValue(of(true));
    component.verticalProfileService.profile.set({
      ...component.verticalProfileService.profile(),
      code: 'RETAIL',
      defaultCancellationPolicy: 'RESTOCK_OR_DAMAGE',
    });

    component.openCancellation(mockOrders[0]);
    component.confirmCancellation({ ...cashDraft, stockDisposition: 'WASTE' });

    expect(cancelSpy).toHaveBeenCalledWith('ord-1', expect.objectContaining({
      cancellationPolicy: 'RESTOCK_OR_DAMAGE',
      stockDisposition: 'WASTE',
    }));
  });

  it('debe mostrar etiquetas compactas de formato en cash-select-receipt-template (TASK-918)', () => {
    component.availableReceiptTemplates.set([
      {
        id: 'tpl-1',
        code: 'POS_80MM_MIN',
        name: 'Ticket Estándar Térmico',
        paperFormat: 'ROLL_80MM',
        stylePreset: 'MINIMALIST',
        moduleCode: 'POS',
        reportType: 'SALES_RECEIPT',
        htmlTemplate: '<div/>',
        cssStyles: '',
        isSystemPreset: true,
        isActive: true,
      },
      {
        id: 'tpl-2',
        code: 'POS_58MM_MIN',
        name: 'Ticket Mini Compacto',
        paperFormat: 'ROLL_58MM',
        stylePreset: 'MINIMALIST',
        moduleCode: 'POS',
        reportType: 'SALES_RECEIPT',
        htmlTemplate: '<div/>',
        cssStyles: '',
        isSystemPreset: true,
        isActive: true,
      },
    ]);
    component.selectedReceiptTemplateId.set('tpl-1');
    component.viewOrderDetail(mockOrders[0]);
    fixture.detectChanges();

    const selectEl = document.body.querySelector('[data-testid="cash-select-receipt-template"]') as HTMLSelectElement;
    expect(selectEl).toBeTruthy();
    expect(selectEl.className).toContain('max-w-[130px]');
    const optionTexts = Array.from(selectEl.options).map((o) => o.textContent?.trim());
    expect(optionTexts).toEqual(['80mm', '58mm']);
  });

  it('muestra ventas locales pendientes de sincronizar en Control de Caja con estado y botón de sincronización (BUG-1010)', () => {
    component.posService.pendingOrders.set([
      {
        localId: 9,
        clientTransactionId: 'tx-local-9',
        branchId: 'branch-1',
        syncStatus: 'PENDING',
        createdAt: '2026-12-09T12:10:00Z',
        ticketNumber: 'LOCAL-9909',
        totalAmount: 180,
        orderData: {
          branchId: 'branch-1',
          paymentMethod: 'QR',
          clientTransactionId: 'tx-local-9',
          customerName: 'Socio Offline',
          items: [{ dishId: 'd-1', quantity: 1, unitPrice: 180 }],
        },
      },
    ]);
    component.posService.pendingCount.set(1);
    fixture.detectChanges();

    const offlineBox = fixture.nativeElement.querySelector('[data-testid="cash-control-offline-orders"]') as HTMLElement;
    expect(offlineBox).toBeTruthy();
    expect(offlineBox.textContent).toContain('LOCAL-9909');
    expect(offlineBox.textContent).toContain('Pendiente de sincronizar');
  });

  it('debe registrar impresiones vía PosService.recordOrderPrint y resaltar en ámbar cuando receiptPrintCount >= 2 (TASK-1019)', async () => {
    const order = { ...mockOrders[0], receiptPrintCount: 1 };
    component.financeService.shiftOrders.set([order, ...mockOrders.slice(1)]);
    component.availableReceiptTemplates.set([
      {
        id: 'tpl-1',
        code: 'POS_80MM_MIN',
        name: 'Ticket Estándar Térmico',
        paperFormat: 'ROLL_80MM',
        stylePreset: 'MINIMALIST',
        moduleCode: 'POS',
        reportType: 'SALES_RECEIPT',
        htmlTemplate: '<div/>',
        cssStyles: '',
        isSystemPreset: true,
        isActive: true,
      },
    ]);
    component.selectedReceiptTemplateId.set('tpl-1');
    component.viewOrderDetail(order);
    fixture.detectChanges();

    const recordSpy = vi
      .spyOn(component.posService, 'recordOrderPrint')
      .mockReturnValue(of({ ...order, receiptPrintCount: 2, lastPrintedAt: '2026-12-09T18:00:00Z' }));
    const printSpy = vi.spyOn(component.reportPrintService, 'printReceipt').mockResolvedValue();

    await component.printOrder(order);
    fixture.detectChanges();

    expect(printSpy).toHaveBeenCalled();
    expect(recordSpy).toHaveBeenCalledWith('ord-1');
    expect(component.financeService.shiftOrders()[0].receiptPrintCount).toBe(2);
    expect(component.selectedOrder()?.receiptPrintCount).toBe(2);

    const badge = fixture.nativeElement.querySelector('[data-testid="cash-order-print-count"]') as HTMLElement;
    expect(badge).toBeTruthy();
    expect(badge.textContent).toContain('2');
    expect(badge.className).toContain('bg-lightwarning');
  });

  it('debe imprimir el Resumen de Turno usando FINANCE / SHIFT_SUMMARY y ReportPrintService.printDocument (TASK-1020)', async () => {
    const shiftTpl = {
      id: 'tpl-shift-80',
      code: 'FINANCE_SHIFT_80MM',
      name: 'Resumen Cierre 80mm',
      moduleCode: 'FINANCE',
      reportType: 'SHIFT_SUMMARY',
      paperFormat: 'ROLL_80MM' as const,
      stylePreset: 'DETAILED' as const,
      htmlTemplate: '<div>{{shiftCode}}</div>',
      cssStyles: '',
      isSystemPreset: true,
      isActive: true,
    };

    const resolveSpy = vi
      .spyOn(component.reportingService!, 'resolveTemplate')
      .mockReturnValue(of(shiftTpl));
    const printDocSpy = vi
      .spyOn(component.reportPrintService, 'printDocument')
      .mockResolvedValue();

    await component.printShiftSummary();

    expect(resolveSpy).toHaveBeenCalledWith('FINANCE', 'SHIFT_SUMMARY', 'branch-1');
    expect(printDocSpy).toHaveBeenCalledWith(
      shiftTpl,
      expect.objectContaining({
        shiftCode: 'SHIFT-10',
        expectedCashFormatted: '500.00',
      }),
      expect.stringContaining('SHIFT-10')
    );
  });

  describe('Autorizaciones con PIN en caja (BUG-1104)', () => {
    const pendingExpenseAuth: ShiftAuthorizationDto = {
      id: 'auth-exp',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      requestType: 'EXPENSE',
      referenceId: 'exp-1',
      requestedBy: 'cajero-1',
      requestedByName: 'cajero1',
      amount: 20,
      status: 'PENDING',
      justification: 'Hielo bolsa grande',
      createdAt: '2026-10-30T10:45:00Z',
    };
    const el = (testId: string) =>
      fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement | null;
    const click = (testId: string) => {
      const host = el(testId)!;
      ((host.matches('button') ? host : host.querySelector('button')) as HTMLButtonElement).click();
      fixture.detectChanges();
    };
    const fill = (testId: string, value: string) => {
      const input = el(testId) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };
    const enterPin = (pin: string) => [...pin].forEach((n) => click(`pin-num-${n}`));

    it('registra un gasto autorizándolo en el acto con el PIN del supervisor', () => {
      const spy = vi.spyOn(financeService, 'createExpense').mockReturnValue(
        of({ ...mockExpenses[0], approvalStatus: 'APPROVED' as const })
      );
      click('btn-new-request');
      click('request-expense');
      fill('input-expense-desc', 'Bolsa de hielo');
      fill('input-expense-amount', '35');
      click('expense-auth-pin');
      expect((el('btn-submit-expense') as HTMLButtonElement).disabled).toBe(true);
      enterPin('4321');
      click('btn-submit-expense');

      expect(spy).toHaveBeenCalledWith(
        expect.objectContaining({
          branchId: 'branch-1',
          cashShiftId: 'shift-100',
          description: 'Bolsa de hielo',
          amount: 35,
          supervisorPin: '4321',
        })
      );
      expect(el('input-expense-desc')).toBeNull();
    });

    it('sin PIN envía el gasto a autorización y avisa que queda pendiente', () => {
      const spy = vi.spyOn(financeService, 'createExpense').mockReturnValue(of(mockExpenses[0]));
      const info = vi.spyOn(component.notifService, 'info');
      click('btn-new-request');
      click('request-expense');
      fill('input-expense-desc', 'Taxi');
      fill('input-expense-amount', '15');
      click('btn-submit-expense');

      expect(spy.mock.calls[0][0].supervisorPin).toBeUndefined();
      expect(info).toHaveBeenCalledWith(expect.stringContaining('pendiente'));
    });

    it('conserva el formulario del gasto si el PIN es rechazado', () => {
      vi.spyOn(financeService, 'createExpense').mockReturnValue(
        throwError(() => ({ error: { detail: 'El PIN de supervisor ingresado es inválido' } }))
      );
      click('btn-new-request');
      click('request-expense');
      fill('input-expense-desc', 'Bolsa de hielo');
      fill('input-expense-amount', '35');
      click('expense-auth-pin');
      enterPin('1111');
      click('btn-submit-expense');

      expect((el('input-expense-desc') as HTMLInputElement).value).toBe('Bolsa de hielo');
    });

    it('autoriza con PIN cualquier solicitud de la cola, no solo anulaciones', () => {
      const spy = vi.spyOn(financeService, 'approveAuthorizationWithPin').mockReturnValue(
        of({ ...pendingExpenseAuth, status: 'APPROVED' as const })
      );
      financeService.authorizations.set([pendingExpenseAuth]);
      component.activeTab.set('authorizations');
      fixture.detectChanges();

      expect(el('pending-auth-notice')?.textContent).toContain('1 autorización pendiente');
      click('btn-request-pin');
      expect(el('authorize-pin-drawer')?.textContent).toContain('Hielo bolsa grande');
      enterPin('4321');
      click('btn-confirm-authorize-pin');

      expect(spy).toHaveBeenCalledWith('auth-exp', '4321', undefined, undefined);
      expect(el('authorize-pin-drawer')).toBeNull();
    });

    describe('Autorizar todas con un solo PIN (ADR-0045 §5)', () => {
      const extraction: ShiftAuthorizationDto = {
        ...pendingExpenseAuth,
        id: 'auth-ext',
        requestType: 'WAREHOUSE_EXTRACTION',
        amount: 0,
        justification: 'Faltan gaseosas',
      };
      const digitalRefund: ShiftAuthorizationDto = {
        ...pendingExpenseAuth,
        id: 'auth-digital',
        requestType: 'ORDER_CANCELLATION',
        referenceId: 'ord-2',
        amount: 120,
        payload: { refundMethod: 'DIGITAL', ticketNumber: '1002' },
      };
      let approve: ReturnType<typeof vi.spyOn>;
      let validate: ReturnType<typeof vi.spyOn>;

      beforeEach(() => {
        validate = vi.spyOn(financeService, 'validateSupervisorPin').mockReturnValue(of({ valid: true }));
        approve = vi
          .spyOn(financeService, 'approveAuthorizationWithPin')
          .mockImplementation((id: string) => of({ ...pendingExpenseAuth, id, status: 'APPROVED' as const }));
        financeService.authorizations.set([pendingExpenseAuth, extraction, digitalRefund]);
        component.activeTab.set('authorizations');
        fixture.detectChanges();
        click('btn-approve-all');
      });

      it('muestra la lista y el total, y avisa que la devolución digital queda fuera', () => {
        const drawer = el('authorize-all-pin-drawer')!;

        expect(drawer.querySelectorAll('[data-testid="approve-all-item"]').length).toBe(2);
        expect(el('approve-all-total')?.textContent).toContain('20');
        expect(el('approve-all-excluded')?.textContent).toContain('1 devolución digital');
      });

      it('autoriza todas las de la lista con el mismo PIN, pedido una sola vez', () => {
        const success = vi.spyOn(component.notifService, 'success');
        enterPin('4321');
        click('btn-confirm-authorize-all');

        expect(validate).toHaveBeenCalledWith({ branchId: 'branch-1', pin: '4321' });
        expect(approve.mock.calls.map((call: unknown[]) => [call[0], call[1]])).toEqual([
          ['auth-exp', '4321'],
          ['auth-ext', '4321'],
        ]);
        expect(success).toHaveBeenCalledWith('2 solicitudes autorizadas.');
        expect(el('authorize-all-pin-drawer')).toBeNull();
      });

      it('con un PIN inválido no autoriza ninguna y deja el panel abierto', () => {
        validate.mockReturnValue(of({ valid: false }));
        const error = vi.spyOn(component.notifService, 'error');
        enterPin('1111');
        click('btn-confirm-authorize-all');

        expect(approve).not.toHaveBeenCalled();
        expect(error).toHaveBeenCalledWith(expect.stringContaining('PIN'));
        expect(el('authorize-all-pin-drawer')).not.toBeNull();
      });

      it('si el PIN no alcanza para alguna, autoriza el resto y dice cuál falta', () => {
        approve.mockImplementation((id: string) =>
          id === 'auth-ext'
            ? throwError(() => ({ error: { detail: 'Requiere un supervisor de turnos.' } }))
            : of({ ...pendingExpenseAuth, id, status: 'APPROVED' as const })
        );
        const error = vi.spyOn(component.notifService, 'error');
        enterPin('4321');
        click('btn-confirm-authorize-all');

        expect(error).toHaveBeenCalledWith(
          '1 autorizada y 1 sigue pendiente: Requiere un supervisor de turnos.'
        );
      });
    });

    it('no inicia el cierre mientras tenga autorizaciones pendientes y lleva a resolverlas', () => {
      const startSpy = vi.spyOn(financeService, 'startClosing');
      financeService.authorizations.set([pendingExpenseAuth]);
      fixture.detectChanges();
      click('btn-close-shift');

      expect(startSpy).not.toHaveBeenCalled();
      expect(component.activeTab()).toBe('authorizations');
      expect(el('pending-auth-notice')?.textContent).toContain('1 autorización pendiente');
    });

    it('ejecuta sin PIN una anulación que el supervisor ya aprobó en remoto', () => {
      const cancelSpy = vi
        .spyOn(component.posService, 'cancelOrder')
        .mockReturnValue(of({ ...mockOrders[0], orderStatus: 'CANCELLED' }));
      financeService.authorizations.set([
        { ...pendingExpenseAuth, id: 'auth-ok', requestType: 'ORDER_CANCELLATION', referenceId: 'ord-1', status: 'APPROVED' },
      ]);
      component.openCancellation(mockOrders[0]);
      fixture.detectChanges();

      expect(el('cancel-authorization-notice')?.textContent).toContain('Un supervisor ya autorizó');
      expect(el('pin-keypad')).toBeNull();
      click('btn-submit-cancellation');

      expect(cancelSpy).toHaveBeenCalledWith(
        'ord-1',
        expect.objectContaining({ authorizationRequestId: 'auth-ok' })
      );
    });
  });

  describe('Filas para móvil (TASK-1135)', () => {
    const cellText = (row: Element | null, slot: string): string =>
      row?.querySelector(`[data-stacked-cell="${slot}"]`)?.textContent ?? '';
    const labelsOf = (row: Element | null): (string | null)[] =>
      Array.from(row?.querySelectorAll('[data-stacked-cell="value"]') ?? []).map((c) => c.getAttribute('data-stacked-label'));
    const firstRow = (): Element | null =>
      (fixture.nativeElement as HTMLElement).querySelector('table.stacked-rows tbody tr[role="row"]');

    it('ventas: destaca ticket y total, e identifica los demás datos', () => {
      component.onContextTabChange('orders');
      fixture.detectChanges();

      expect(cellText(firstRow(), 'title')).toContain(`#${component.filteredOrders()[0].ticketNumber}`);
      expect(cellText(firstRow(), 'status')).toContain('Bs.');
      expect(labelsOf(firstRow())).toEqual(['Hora', 'Modalidad', 'Cliente', 'Cajero', 'Método de pago', 'Ítems']);
    });

    it('detalle de una venta: destaca producto y subtotal', () => {
      component.onContextTabChange('my-shifts');
      component.viewOrderDetail(mockOrders[0]);
      fixture.detectChanges();
      const title = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('[data-stacked-cell="title"]')).find((c) =>
        c.textContent?.includes(mockOrders[0].items[0].dishName)
      );

      expect(cellText(title?.parentElement ?? null, 'status')).toContain('Bs.');
      expect(labelsOf(title?.parentElement ?? null)).toEqual(['Cantidad', 'Precio unitario']);
    });
  });

  describe('Cierre de turno (TASK-1137)', () => {
    const el = (id: string): HTMLElement | null =>
      (fixture.nativeElement as HTMLElement).querySelector(`[data-testid="${id}"]`);
    const click = (id: string): void => {
      const host = el(id) as HTMLElement;
      (host.querySelector('button') ?? host).click();
      fixture.detectChanges();
    };
    const fill = (id: string, value: string): void => {
      const input = el(id) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };
    const closing: CashShiftDto = {
      ...mockShift,
      status: 'CLOSING',
      expectedCash: undefined,
      closedBy: 'cajero-1',
      closedByName: 'cajero1',
    };
    const showShift = (shift: CashShiftDto): void => {
      financeService.currentShift.set(shift);
      financeService.activeShifts.set([shift]);
      fixture.detectChanges();
    };
    const openClosing = (shift: CashShiftDto = closing): void => {
      showShift(shift);
      click('btn-continue-closing');
    };

    describe('con mostrador', () => {
      const line = {
        itemId: 'item-1',
        code: 'SODA',
        name: 'Soda',
        unit: 'UND',
        openingQuantity: null,
        openingDifference: null,
        countedQuantity: null,
        zeroReason: null,
        expectedQuantity: null,
        difference: null,
      };
      const count = (extra = {}) => ({
        shiftId: 'shift-100',
        counterName: 'Mostrador',
        shiftStatus: 'CLOSING',
        verifiedAt: null,
        lines: [{ ...line, ...extra }],
      });
      const withCounter: CashShiftDto = { ...closing, counter: { status: 'PENDING', verified: true } };

      it('cuenta caja y mostrador antes de confirmar y muestra las diferencias después', () => {
        const counter = TestBed.inject(CounterService);
        const getSpy = vi.spyOn(counter, 'get').mockReturnValue(of(count()));
        const saveSpy = vi.spyOn(counter, 'saveCount').mockReturnValue(of(count()));
        const confirmSpy = vi.spyOn(financeService, 'closeShift').mockReturnValue(
          of({
            ...withCounter,
            status: 'IN_REVIEW' as const,
            actualCash: 490,
            difference: 0,
            counter: { status: 'CONFIRMED' as const, verified: true, productsWithDifference: 1 },
          })
        );
        openClosing(withCounter);
        expect(el('module-context-extension-bar')?.textContent).toContain('Paso 1 de 3');

        fill('input-actual-cash', '490');
        click('btn-closing-continue');
        expect(el('closing-counter-step')).not.toBeNull();
        expect((el('btn-closing-continue')?.querySelector('button') as HTMLButtonElement).disabled).toBe(true);

        fill('counter-qty-SODA', '0');
        expect((el('btn-closing-continue')?.querySelector('button') as HTMLButtonElement).disabled).toBe(true);
        fill('counter-reason-SODA', 'Se rompieron');
        click('btn-closing-continue');
        getSpy.mockReturnValue(of(count({ countedQuantity: 0, expectedQuantity: 2, difference: -2 })));
        click('btn-closing-confirm');

        expect(saveSpy).toHaveBeenCalledWith('shift-100', [{ itemId: 'item-1', quantity: 0, zeroReason: 'Se rompieron' }]);
        expect(confirmSpy).toHaveBeenCalledWith('shift-100', { actualCash: 490, notes: undefined, counterNotes: undefined });
        expect(el('closing-counter-result')?.textContent).toContain('1 producto(s) con diferencia');
        expect(el('closing-counter-result')?.textContent).toContain('Faltan 2 UND');
      });

      it('si solo se devolvió el mostrador, se corrige sin volver a contar la caja y se exige explicarlo', async () => {
        const counter = TestBed.inject(CounterService);
        vi.spyOn(counter, 'get').mockReturnValue(of(count({ countedQuantity: 5 })));
        vi.spyOn(counter, 'saveCount').mockReturnValue(of(count()));
        const confirmSpy = vi
          .spyOn(financeService, 'closeShift')
          .mockReturnValue(of({ ...withCounter, status: 'IN_REVIEW' as const }));
        const returned: CashShiftDto = {
          ...withCounter,
          status: 'RETURNED',
          actualCash: 490,
          counter: { status: 'RETURNED', verified: true, returnReason: 'Revisa las sodas' },
        };
        component.openClosing(returned);
        await fixture.whenStable();

        expect(el('input-actual-cash')).toBeNull();
        expect(el('shift-closing')?.textContent).toContain('Revisa las sodas');
        expect((el('counter-qty-SODA') as HTMLInputElement).value).toBe('5');
        expect((el('btn-closing-continue')?.querySelector('button') as HTMLButtonElement).disabled).toBe(true);

        fill('counter-qty-SODA', '6');
        fill('input-counter-notes', 'Había una en la heladera');
        click('btn-closing-continue');
        click('btn-closing-confirm');

        expect(confirmSpy).toHaveBeenCalledWith('shift-100', {
          actualCash: 490,
          notes: undefined,
          counterNotes: 'Había una en la heladera',
        });
      });

      it('muestra la opción Mostrador y avisa en ventas mientras no se verificó', () => {
        showShift({ ...mockShift, counter: { status: 'PENDING', verified: false } });

        expect(el('tab-counter')).not.toBeNull();
        expect(el('counter-unverified')).not.toBeNull();

        showShift(mockShift);
        expect(el('tab-counter')).toBeNull();
        expect(el('counter-unverified')).toBeNull();
      });
    });

    it('cuenta a ciegas y muestra la diferencia solo después de confirmar', () => {
      vi.spyOn(financeService, 'startClosing').mockReturnValue(of(closing));
      const confirmSpy = vi.spyOn(financeService, 'closeShift').mockReturnValue(
        of({ ...closing, status: 'IN_REVIEW' as const, actualCash: 490, expectedCash: 500, difference: -10 })
      );
      click('btn-close-shift');

      expect(el('module-context-extension-bar')?.textContent).toContain('Paso 1 de 2');
      expect((el('input-actual-cash') as HTMLInputElement).value).toBe('');
      expect((el('btn-closing-continue')?.querySelector('button') as HTMLButtonElement).disabled).toBe(true);
      expect(el('shift-closing')?.textContent).not.toContain('500.00');

      fill('input-actual-cash', '490');
      fill('input-closing-notes', 'Faltan 10');
      click('btn-closing-continue');
      expect(el('module-context-extension-bar')?.textContent).toContain('Paso 2 de 2');
      expect(el('shift-closing')?.textContent).not.toContain('Faltante');

      click('btn-closing-confirm');
      expect(confirmSpy).toHaveBeenCalledWith('shift-100', { actualCash: 490, notes: 'Faltan 10' });
      expect(el('closing-result')?.textContent).toContain('500.00');
      expect(el('closing-result')?.textContent).toContain('Faltante');

      click('btn-closing-finish');
      expect(el('shift-closing')).toBeNull();
    });

    it('acepta una caja vacía: cero es un conteo válido', () => {
      openClosing();
      fill('input-actual-cash', '0');
      expect((el('btn-closing-continue')?.querySelector('button') as HTMLButtonElement).disabled).toBe(false);
    });

    it('guarda el avance al volver y permite continuar', async () => {
      const saveSpy = vi
        .spyOn(financeService, 'saveClosing')
        .mockImplementation((_, draft) => of({ ...closing, actualCash: draft.actualCash ?? undefined, cashierNotes: draft.notes }));
      openClosing({ ...closing, actualCash: 120, cashierNotes: 'Monedas' });
      await fixture.whenStable();
      expect((el('input-actual-cash') as HTMLInputElement).value).toBe('120');

      fill('input-actual-cash', '130');
      click('module-context-back-btn');

      expect(saveSpy).toHaveBeenCalledWith('shift-100', { actualCash: 130, notes: 'Monedas' });
      expect(el('shift-closing')).toBeNull();
    });

    it('en cierre pausa los gastos y las ventas, y no permite abrir otro turno', () => {
      showShift(closing);
      expect(el('shift-status-badge')?.textContent).toContain('En cierre');
      expect(el('btn-new-request')).toBeNull();
      expect(el('btn-open-shift')).toBeNull();
      expect(el('btn-continue-closing')).toBeTruthy();
    });

    it('el dueño del cierre lo cancela sin motivo', () => {
      const spy = vi.spyOn(financeService, 'cancelClosing').mockReturnValue(of(mockShift));
      openClosing();
      click('btn-cancel-closing');
      expect(spy).toHaveBeenCalledWith('shift-100', undefined);
      expect(el('shift-closing')).toBeNull();
    });

    it('un cajero no puede cancelar el cierre de otra persona; un supervisor sí, con motivo', () => {
      const spy = vi.spyOn(financeService, 'cancelClosing').mockReturnValue(of(mockShift));
      const others = { ...closing, closedBy: 'cajero-2', closedByName: 'cajero2' };
      openClosing(others);
      expect(el('shift-closing')?.textContent).toContain('cajero2');
      expect(el('btn-cancel-closing')).toBeNull();

      const auth = TestBed.inject(AuthService);
      auth.currentUser.update((user) => ({ ...user!, role: 'BRANCH_MANAGER', permissions: ['finance:shifts_supervisor'] }));
      fixture.detectChanges();
      click('btn-cancel-closing');
      expect(spy).not.toHaveBeenCalled();
      fill('input-cancel-reason', 'Se retiró');
      click('btn-confirm-cancel-closing');
      expect(spy).toHaveBeenCalledWith('shift-100', 'Se retiró');
    });

    it('no ofrece cerrar el turno propio de otro cajero', () => {
      showShift({ ...mockShift, sharingMode: 'INDIVIDUAL', openedBy: 'cajero-2' });
      expect(el('btn-close-shift')).toBeNull();
      showShift({ ...mockShift, sharingMode: 'SHARED', openedBy: 'cajero-2' });
      expect(el('btn-close-shift')).toBeTruthy();
    });

    it('no inicia el cierre con ventas sin sincronizar', () => {
      const spy = vi.spyOn(financeService, 'startClosing');
      component.posService.pendingOrders.set([{ localId: 1 } as never]);
      component.startClosing();
      expect(spy).not.toHaveBeenCalled();
      expect(component.activeTab()).toBe('orders');
    });

    it('el efectivo esperado en gaveta solo aparece cuando el servidor lo envía', () => {
      showShift({ ...mockShift, expectedCash: undefined });
      expect(el('kpi-drawer-cash')?.textContent).toContain('Fondo inicial');
      expect(el('kpi-drawer-cash')?.textContent).toContain('200.00');
      showShift(mockShift);
      expect(el('kpi-drawer-cash')?.textContent).toContain('500.00');
    });

    it('corrige un turno devuelto desde Mis Turnos', () => {
      const returned: CashShiftDto = {
        ...mockShift,
        id: 'shift-ret',
        status: 'RETURNED',
        actualCash: 490,
        difference: -10,
        returnReason: 'Revisa los billetes',
      };
      vi.spyOn(financeService, 'getMyClosedShifts').mockReturnValue(of({ items: [returned], total: 1 }));
      const confirmSpy = vi.spyOn(financeService, 'closeShift').mockReturnValue(
        of({ ...returned, status: 'IN_REVIEW' as const, actualCash: 500, difference: 0 })
      );
      component.onContextTabChange('my-shifts');
      fixture.detectChanges();
      expect(el('my-shift-row')?.textContent).toContain('Devuelto');

      click('my-shift-correct-btn');
      expect(el('module-context-extension-bar')?.textContent).toContain('Volver a Mis Turnos');
      expect(el('shift-closing')?.textContent).toContain('Revisa los billetes');
      expect(el('btn-cancel-closing')).toBeNull();
      expect(el('btn-closing-save')).toBeNull();

      fill('input-actual-cash', '500');
      click('btn-closing-continue');
      click('btn-closing-confirm');
      expect(confirmSpy).toHaveBeenCalledWith('shift-ret', { actualCash: 500, notes: undefined });
    });
  });

  describe('Mis Turnos (TASK-1126)', () => {
    const closedShift: CashShiftDto = {
      ...mockShift,
      id: 'shift-old',
      status: 'IN_REVIEW',
      closedAt: '2026-10-29T22:00:00Z',
      actualCash: 490,
      difference: -10,
    };

    it('lista los turnos propios paginados y abre su detalle', () => {
      const listSpy = vi
        .spyOn(financeService, 'getMyClosedShifts')
        .mockReturnValue(of({ items: [closedShift], total: 23 }));
      const detailSpy = vi.spyOn(financeService, 'getShiftAuditDetail').mockReturnValue(
        of({ shift: closedShift, cashSales: 350, cardSales: 120, qrSales: 55, transferSales: 25, orders: [], expenses: [], refunds: [], history: [] })
      );
      component.onContextTabChange('my-shifts');
      fixture.detectChanges();
      const root = fixture.nativeElement as HTMLElement;

      expect(listSpy).toHaveBeenCalledWith(0, 10);
      expect(root.querySelector('[data-testid="my-shift-row"]')?.textContent).toContain('Faltante');

      (root.querySelector('[data-testid="my-shifts-pagination-page-1"]') as HTMLButtonElement).click();
      fixture.detectChanges();
      expect(listSpy).toHaveBeenLastCalledWith(1, 10);

      (root.querySelector('[data-testid="my-shift-detail-btn"]') as HTMLButtonElement).click();
      fixture.detectChanges();
      expect(detailSpy).toHaveBeenCalledWith('shift-old');
      expect(root.querySelector('[data-testid="review-cash-card"]')?.textContent).toContain('490.00');
      expect(root.querySelector('[data-testid="module-context-extension-chip"]')?.textContent).toContain('En revisión');
      expect(root.querySelector('[data-testid="btn-consolidate-shift"]')).toBeNull();

      (root.querySelector('[data-testid="module-context-back-btn"]') as HTMLButtonElement).click();
      fixture.detectChanges();
      expect(root.querySelector('[data-testid="shift-review"]')).toBeNull();
      expect(root.querySelector('[data-testid="my-shift-row"]')).toBeTruthy();
    });

    it('en móvil presenta cada turno como fila con sus importes identificados (TASK-1135)', () => {
      vi.spyOn(financeService, 'getMyClosedShifts').mockReturnValue(of({ items: [closedShift], total: 1 }));
      component.onContextTabChange('my-shifts');
      fixture.detectChanges();
      const row = (fixture.nativeElement as HTMLElement).querySelector('[data-testid="my-shift-row"]') as HTMLElement;
      const labels = Array.from(row.querySelectorAll('[data-stacked-cell="value"]')).map((c) => c.getAttribute('data-stacked-label'));

      expect(labels).toEqual(['Estado', 'Fondo inicial', 'Ventas', 'Efectivo esperado', 'Efectivo contado']);
      expect(row.querySelector('[data-stacked-cell="status"]')?.textContent).toContain('Faltante');
      expect(row.querySelector('[data-stacked-cell="action"] button')).toBeTruthy();
    });

    it('muestra estado vacío si aún no cerró turnos', () => {
      vi.spyOn(financeService, 'getMyClosedShifts').mockReturnValue(of({ items: [], total: 0 }));
      component.onContextTabChange('my-shifts');
      fixture.detectChanges();
      expect(fixture.nativeElement.textContent).toContain('Aún no tienes turnos cerrados');
    });
  });

  it('abre turno con el panel compartido usando la sucursal activa (BUG-1107)', () => {
    financeService.loadCurrentShift = () => {
      financeService.currentShift.set(null);
      return of(null);
    };
    financeService.loadActiveShifts = () => {
      financeService.activeShifts.set([]);
      return of([]);
    };
    component.selectedShiftId.set(null);
    component.refreshAll();
    fixture.detectChanges();
    const spy = vi.spyOn(financeService, 'openShift').mockReturnValue(of(mockShift));
    const root = fixture.nativeElement as HTMLElement;

    (root.querySelector('[data-testid="btn-open-shift"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    (root.querySelector('[data-testid="confirm-open-shift-btn"]') as HTMLButtonElement).click();

    expect(spy).toHaveBeenCalledWith({ branchId: 'branch-1', initialCash: 200 });
  });

  it('el indicador de gastos muestra solo los del turno activo, no los de toda la sucursal', () => {
    financeService.expenses.set([{ ...mockExpenses[1], cashShiftId: 'shift-anterior', amount: 75 }]);
    fixture.detectChanges();
    const kpi = fixture.nativeElement.querySelector('[data-testid="kpi-approved-expenses"]') as HTMLElement;
    expect(kpi.textContent).toContain('50.00');
  });
});
