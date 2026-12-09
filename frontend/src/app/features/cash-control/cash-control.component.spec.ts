import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, expect, it, beforeEach } from 'vitest';
import { of } from 'rxjs';

import { CashControlComponent } from './cash-control.component';
import { FinanceService } from '../../core/services/finance.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { CashShiftDto, ExpenseDto } from '../../core/models/finance.models';
import { OrderDto } from '../../core/models/pos.models';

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

  it('debe alternar entre pestañas y filtrar gastos', () => {
    component.activeTab.set('expenses');
    expect(component.activeTab()).toBe('expenses');

    component.expenseFilter.set('PENDING_APPROVAL');
    expect(component.filteredExpenses().length).toBe(1);
    expect(component.filteredExpenses()[0].id).toBe('exp-1');

    component.expenseFilter.set('APPROVED');
    expect(component.filteredExpenses().length).toBe(1);
    expect(component.filteredExpenses()[0].id).toBe('exp-2');
  });

  it('debe calcular la diferencia del recuento ciego en el cierre de turno', () => {
    // Expected drawer cash = 500
    component.actualCashInput.set(500);
    expect(component.liveDifference()).toBe(0);

    component.actualCashInput.set(520);
    expect(component.liveDifference()).toBe(20); // Sobrante

    component.actualCashInput.set(480);
    expect(component.liveDifference()).toBe(-20); // Faltante
  });

  it('debe abrir modal de cancelación con datos de la orden seleccionada', () => {
    expect(component.showCancelOrderModal()).toBe(false);

    component.openCancelOrderModal(mockOrders[0]);

    expect(component.showCancelOrderModal()).toBe(true);
    expect(component.orderToCancel()?.id).toBe('ord-1');
    expect(component.cancelRefundMethod()).toBe('CASH');
    expect(component.cancelReason()).toBe('CUSTOMER_RETRACTED');
    expect(component.cancelWasPrepared()).toBe(false);
  });

  it('debe manipular el PIN táctil correctamente', () => {
    component.openCancelOrderModal(mockOrders[0]);

    component.appendPinDigit('1');
    component.appendPinDigit('2');
    component.appendPinDigit('3');
    component.appendPinDigit('4');
    expect(component.supervisorPin()).toBe('1234');

    component.removePinLastDigit();
    expect(component.supervisorPin()).toBe('123');

    component.clearPin();
    expect(component.supervisorPin()).toBe('');
  });

  it('debe invocar posService.cancelOrder al confirmar con PIN válido', () => {
    const cancelSpy = vi.spyOn(component.posService, 'cancelOrder').mockReturnValue(
      of({ ...mockOrders[0], orderStatus: 'CANCELLED' })
    );

    component.openCancelOrderModal(mockOrders[0]);
    component.supervisorPin.set('9876');
    component.cancelNotes.set('Error en mesa');
    component.confirmCancelWithPin();

    expect(cancelSpy).toHaveBeenCalledWith('ord-1', {
      cancellationReason: 'CUSTOMER_RETRACTED',
      cancellationNotes: 'Error en mesa',
      refundMethod: 'CASH',
      wasPrepared: false,
      supervisorPin: '9876',
      authorizationRequestId: undefined,
    });
    expect(component.showCancelOrderModal()).toBe(false);
  });

  it('debe invocar financeService.createAuthorization al enviar a cola remota', () => {
    const authSpy = vi.spyOn(component.financeService, 'createAuthorization').mockReturnValue(
      of({
        id: 'auth-99',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        requestType: 'ORDER_CANCELLATION',
        referenceId: 'ord-1',
        requestedBy: 'cajero-1',
        amount: 150,
        status: 'PENDING',
        createdAt: '2026-11-08T01:00:00Z',
      })
    );

    component.openCancelOrderModal(mockOrders[0]);
    component.sendToRemoteQueue();

    expect(authSpy).toHaveBeenCalledWith({
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      requestType: 'ORDER_CANCELLATION',
      referenceId: 'ord-1',
      amount: 150,
      justification: 'Cancelación venta #1001 (CUSTOMER_RETRACTED).',
    });
    expect(component.showCancelOrderModal()).toBe(false);
  });

  it('debe enviar amount=order.totalAmount al enviar devolución QR/DIGITAL o NO_REFUND a cola remota (TASK-701 / PB-077)', () => {
    const authSpy = vi.spyOn(component.financeService, 'createAuthorization').mockReturnValue(
      of({
        id: 'auth-100',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        requestType: 'ORDER_CANCELLATION',
        referenceId: 'ord-3',
        requestedBy: 'cajero-1',
        amount: 80,
        status: 'PENDING',
        createdAt: '2026-11-08T01:00:00Z',
      })
    );

    // Orden cobrada con QR -> openCancelOrderModal asigna cancelRefundMethod = 'DIGITAL'
    component.openCancelOrderModal(mockOrders[2]);
    expect(component.cancelRefundMethod()).toBe('DIGITAL');
    component.sendToRemoteQueue();

    expect(authSpy).toHaveBeenLastCalledWith({
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      requestType: 'ORDER_CANCELLATION',
      referenceId: 'ord-3',
      amount: 80,
      justification: 'Cancelación venta #1003 (CUSTOMER_RETRACTED).',
    });

    // También validar cuando el método de devolución es NO_REFUND
    component.openCancelOrderModal(mockOrders[2]);
    component.cancelRefundMethod.set('NO_REFUND' as never);
    component.sendToRemoteQueue();

    expect(authSpy).toHaveBeenLastCalledWith({
      branchId: 'branch-1',
      cashShiftId: 'shift-100',
      requestType: 'ORDER_CANCELLATION',
      referenceId: 'ord-3',
      amount: 80,
      justification: 'Cancelación venta #1003 (CUSTOMER_RETRACTED).',
    });
  });

  it('debe alternar a pestaña de autorizaciones de turno', () => {
    component.activeTab.set('authorizations');
    expect(component.activeTab()).toBe('authorizations');
  });

  it('debe enviar cancellationPolicy y stockDisposition cuando el perfil vertical usa RESTOCK_OR_DAMAGE (TASK-802)', () => {
    const cancelSpy = vi.spyOn(component.posService, 'cancelOrder').mockReturnValue(
      of({ ...mockOrders[0], orderStatus: 'CANCELLED' })
    );
    component.verticalProfileService.profile.set({
      ...component.verticalProfileService.profile(),
      code: 'RETAIL',
      defaultCancellationPolicy: 'RESTOCK_OR_DAMAGE',
    });

    component.openCancelOrderModal(mockOrders[0]);
    component.cancelStockDisposition.set('WASTE');
    component.supervisorPin.set('1234');
    component.confirmCancelWithPin();

    expect(cancelSpy).toHaveBeenCalledWith('ord-1', expect.objectContaining({
      cancellationPolicy: 'RESTOCK_OR_DAMAGE',
      stockDisposition: 'WASTE',
      supervisorPin: '1234',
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

  it('debe mostrar el desglose real por método de pago (QR, Transferencia, Tarjeta, Efectivo) en el modal de cierre de caja (TASK-1002)', () => {
    const updatedShift = {
      ...component.financeService.currentShift()!,
      totalCashSales: 350,
      totalCardSales: 120,
      totalOtherSales: 80,
      salesByPaymentMethod: {
        CASH: 350,
        QR: 55,
        CARD: 120,
        TRANSFER: 25,
      },
    };
    component.financeService.currentShift.set(updatedShift);
    component.financeService.activeShifts.set([updatedShift]);
    component.openCloseShiftModal();
    fixture.detectChanges();

    const breakdownEl = document.body.querySelector('[data-testid="close-shift-payment-breakdown"]') as HTMLElement;
    expect(breakdownEl).toBeTruthy();
    expect(breakdownEl.textContent).toContain('350.00');
    expect(breakdownEl.textContent).toContain('55.00');
    expect(breakdownEl.textContent).toContain('120.00');
    expect(breakdownEl.textContent).toContain('25.00');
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
});
