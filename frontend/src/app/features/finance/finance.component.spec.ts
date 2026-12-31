import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { describe, expect, it, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';
import { FinanceComponent } from './finance.component';
import { FinanceService } from '../../core/services/finance.service';
import { CatalogService } from '../../core/services/catalog.service';
import { AuthService } from '../../core/services/auth.service';
import { CashShiftDto, CashShiftSummaryDto, ExpenseDto, ServiceSessionOverviewDto } from '../../core/models/finance.models';
import { DailyMenuDto } from '../../core/models/catalog.models';

describe('FinanceComponent', () => {
  let component: FinanceComponent;
  let fixture: ComponentFixture<FinanceComponent>;
  let financeService: FinanceService;

  const mockShift: CashShiftDto = {
    id: 'shift-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    openedBy: 'user-1',
    openedByName: 'admin',
    openedAt: '2026-10-01T10:00:00Z',
    initialCash: 200,
    totalCashSales: 150,
    totalCardSales: 50,
    totalOtherSales: 20,
    totalCashExpenses: 25,
    expectedCash: 325,
    status: 'OPEN',
  };

  const mockExpenses: ExpenseDto[] = [
    {
      id: 'exp-1',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      cashShiftId: 'shift-1',
      expenseType: 'DAILY_OPERATIONAL',
      description: 'Compra de hielo',
      amount: 15,
      paidFromCashDrawer: true,
      approvalStatus: 'PENDING_APPROVAL',
      expenseDate: '2026-10-01',
      createdBy: 'cajero1',
      createdAt: '2026-10-01T11:00:00Z',
    },
    {
      id: 'exp-2',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      cashShiftId: 'shift-1',
      expenseType: 'DAILY_OPERATIONAL',
      description: 'Bolsas y servilletas',
      amount: 25,
      paidFromCashDrawer: true,
      approvalStatus: 'APPROVED',
      expenseDate: '2026-10-01',
      createdBy: 'admin',
      createdAt: '2026-10-01T09:00:00Z',
    },
  ];

  const mockMenusForSessions: DailyMenuDto[] = [
    {
      id: 'm-am',
      name: 'Menú Desayuno',
      priceMode: 'INDIVIDUAL_ITEMS',
      isActive: true,
      isTemplate: true,
      isDefaultForToday: true,
      items: [
        {
          id: 'mi-1',
          dishId: 'dish-1',
          dishName: 'Café Americano',
          dishCode: 'CAF-1',
          suggestedQuota: 20,
          sortOrder: 1,
          allowIndividualSale: true,
          isUnlimited: false,
        },
      ],
      comboIds: ['combo-1'],
    },
    {
      id: 'm-pm-compat',
      name: 'Menú Cena',
      priceMode: 'INDIVIDUAL_ITEMS',
      isActive: true,
      isTemplate: true,
      items: [
        {
          id: 'mi-2',
          dishId: 'dish-2',
          dishName: 'Silpancho',
          dishCode: 'SIL-1',
          suggestedQuota: 15,
          sortOrder: 1,
          allowIndividualSale: true,
          isUnlimited: false,
        },
      ],
      comboIds: [],
    },
    {
      id: 'm-overlap',
      name: 'Menú Solapado',
      priceMode: 'INDIVIDUAL_ITEMS',
      isActive: true,
      isTemplate: true,
      items: [
        {
          id: 'mi-3',
          dishId: 'dish-1',
          dishName: 'Café Americano',
          dishCode: 'CAF-1',
          suggestedQuota: 10,
          sortOrder: 1,
          allowIndividualSale: true,
          isUnlimited: false,
        },
      ],
      comboIds: [],
    },
  ];

  let authService: AuthService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FinanceComponent],
      providers: [
        provideRouter([]),
        FinanceService,
        {
          provide: CatalogService,
          useValue: {
            getDailyMenus: vi.fn().mockReturnValue(of(mockMenusForSessions)),
            getSuggestedMenu: vi.fn().mockReturnValue(of({ suggestedMenu: mockMenusForSessions[0], hasDefaultForToday: true })),
            getCombos: vi.fn().mockReturnValue(of([{ id: 'combo-1', name: 'Combo Mañana', code: 'CMB-1', categoryId: 'c1', basePrice: 20, isActive: true, items: [] }])),
          },
        },
        AuthService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    financeService = TestBed.inject(FinanceService);
    authService = TestBed.inject(AuthService);
    authService.currentUser.set({
      id: 'user-1',
      username: 'admin',
      email: 'admin@test.com',
      role: 'ADMIN_TENANT',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
    });

    // Mock HTTP methods with synchronous observable returns
    financeService.loadCurrentShift = () => {
      financeService.currentShift.set(mockShift);
      return of(mockShift);
    };
    financeService.loadShifts = () => {
      financeService.shifts.set([mockShift]);
      return of([mockShift]);
    };
    financeService.loadShiftsHistory = () => {
      financeService.shifts.set([mockShift]);
      return of([mockShift]);
    };
    financeService.loadExpenses = () => {
      financeService.expenses.set(mockExpenses);
      return of(mockExpenses);
    };
    financeService.loadAuthorizations = () => {
      financeService.authorizations.set([]);
      return of([]);
    };
    financeService.loadServiceSessions = () => {
      financeService.serviceSessions.set([]);
      return of([]);
    };

    fixture = TestBed.createComponent(FinanceComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe crearse correctamente e inicializar datos', () => {
    expect(component).toBeTruthy();
    expect(financeService.currentShift()).toEqual(mockShift);
    expect(financeService.hasOpenShift()).toBe(true);
    expect(financeService.expenses().length).toBe(2);
  });

  it('debe alternar entre pestañas de turnos y gastos', () => {
    expect(component.activeTab()).toBe('shifts');
    component.activeTab.set('expenses');
    expect(component.activeTab()).toBe('expenses');
    expect(component.filteredExpenses().length).toBe(2);
  });

  it('debe filtrar gastos por estado correctamente', () => {
    component.activeTab.set('expenses');
    component.expenseFilter.set('PENDING_APPROVAL');
    expect(component.filteredExpenses().length).toBe(1);
    expect(component.filteredExpenses()[0].id).toBe('exp-1');

    component.expenseFilter.set('APPROVED');
    expect(component.filteredExpenses().length).toBe(1);
    expect(component.filteredExpenses()[0].id).toBe('exp-2');
  });

  describe('Revisión de turnos (TASK-1137)', () => {
    const el = (id: string): HTMLElement | null => fixture.nativeElement.querySelector(`[data-testid="${id}"]`);
    const reviewed = (status: CashShiftDto['status'], difference = -5): CashShiftDto => ({
      ...financeService.shifts()[0],
      id: 'shift-rev',
      status,
      actualCash: 320,
      difference,
    });
    const show = (shift: CashShiftDto): void => {
      component.activeTab.set('shifts');
      financeService.shifts.set([shift]);
      fixture.detectChanges();
    };
    const confirmButton = (): HTMLButtonElement =>
      el('shift-review-dialog')?.querySelector('[data-testid="ui-modal-confirm-btn"] button') as HTMLButtonElement;
    const write = (text: string): void => {
      const input = el('input-consolidation-notes') as HTMLTextAreaElement;
      input.value = text;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };

    it('consolidar con diferencia exige una nota', () => {
      const spy = vi.spyOn(financeService, 'consolidateShift').mockReturnValue(of(reviewed('CONSOLIDATED')));
      show(reviewed('IN_REVIEW'));
      (el('btn-consolidate-shift-rev') as HTMLButtonElement).click();
      fixture.detectChanges();
      expect(confirmButton().disabled).toBe(true);
      write('Se descuenta al cajero');
      confirmButton().click();
      expect(spy).toHaveBeenCalledWith('shift-rev', 'Se descuenta al cajero');
    });

    it('consolidar sin diferencia no exige nota', () => {
      show(reviewed('IN_REVIEW', 0));
      (el('btn-consolidate-shift-rev') as HTMLButtonElement).click();
      fixture.detectChanges();
      expect(confirmButton().disabled).toBe(false);
    });

    it('devuelve un turno en revisión con motivo', () => {
      const spy = vi.spyOn(financeService, 'returnShift').mockReturnValue(of(reviewed('RETURNED')));
      show(reviewed('IN_REVIEW'));
      (el('btn-return-shift-rev') as HTMLButtonElement).click();
      fixture.detectChanges();
      expect(confirmButton().disabled).toBe(true);
      write('Revisa los billetes');
      confirmButton().click();
      expect(spy).toHaveBeenCalledWith('shift-rev', 'Revisa los billetes');
    });

    it('reabre un turno consolidado con motivo', () => {
      const spy = vi.spyOn(financeService, 'reopenShift').mockReturnValue(of(reviewed('IN_REVIEW')));
      show(reviewed('CONSOLIDATED'));
      expect(el('btn-consolidate-shift-rev')).toBeNull();
      (el('btn-reopen-shift-rev') as HTMLButtonElement).click();
      fixture.detectChanges();
      write('Faltó un gasto');
      confirmButton().click();
      expect(spy).toHaveBeenCalledWith('shift-rev', 'Faltó un gasto');
    });

    it('el cierre se hace en Caja, no aquí', () => {
      expect(el('btn-close-shift')).toBeNull();
    });
  });

  it('debe abrir y cerrar modal de apertura de turno', () => {
    component.openOpenShiftModal();
    expect(component.showOpenShiftModal()).toBe(true);

    component.closeOpenShiftModal();
    expect(component.showOpenShiftModal()).toBe(false);
  });

  it('abre el turno con el fondo inicial confirmado en el panel compartido', () => {
    const openSpy = vi.spyOn(financeService, 'openShift');
    component.openOpenShiftModal();
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const input = root.querySelector<HTMLInputElement>('[data-testid="initial-cash-input"]')!;
    input.value = '350';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[data-testid="confirm-open-shift-btn"]') as HTMLElement).click();
    expect(openSpy).toHaveBeenCalledWith(expect.objectContaining({ initialCash: 350 }));
  });

  it('debe alternar a pestaña de autorizaciones remotas', () => {
    component.activeTab.set('authorizations');
    expect(component.activeTab()).toBe('authorizations');
  });

  it('debe invocar financeService.approveAuthorization al aprobar solicitud', () => {
    const approveSpy = vi.spyOn(financeService, 'approveAuthorization').mockReturnValue(
      of({
        id: 'auth-1',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        requestType: 'ORDER_CANCELLATION',
        referenceId: 'ord-1',
        requestedBy: 'user-1',
        amount: 150,
        status: 'APPROVED',
        createdAt: '2026-11-08T01:00:00Z',
      })
    );

    component.onApproveAuthorization({ id: 'auth-1', notes: 'Aprobado ok' });

    expect(approveSpy).toHaveBeenCalledWith('auth-1', 'Aprobado ok', undefined);
    expect(component.feedbackMessage()?.type).toBe('success');
  });

  it('debe invocar financeService.rejectAuthorization al rechazar solicitud', () => {
    const rejectSpy = vi.spyOn(financeService, 'rejectAuthorization').mockReturnValue(
      of({
        id: 'auth-1',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        requestType: 'ORDER_CANCELLATION',
        referenceId: 'ord-1',
        requestedBy: 'user-1',
        amount: 150,
        status: 'REJECTED',
        createdAt: '2026-11-08T01:00:00Z',
      })
    );

    component.onRejectAuthorization({ id: 'auth-1', reason: 'Rechazado por política' });

    expect(rejectSpy).toHaveBeenCalledWith('auth-1', 'Rechazado por política');
    expect(component.feedbackMessage()?.type).toBe('success');
  });

  it('debe aplicar presets de rango de fechas correctamente', () => {
    const historySpy = vi.spyOn(financeService, 'loadShiftsHistory');

    component.setPresetDateRange('today');
    expect(component.filterStartDate()).toBeTruthy();
    expect(component.filterEndDate()).toBe(component.filterStartDate());
    expect(historySpy).toHaveBeenCalled();

    component.setPresetDateRange('last7days');
    expect(component.filterStartDate()).not.toBe(component.filterEndDate());

    component.setPresetDateRange('thisMonth');
    expect(component.filterStartDate().endsWith('-01')).toBe(true);
  });

  it('debe invocar loadShiftsHistory con los filtros seleccionados', () => {
    const historySpy = vi.spyOn(financeService, 'loadShiftsHistory');

    component.filterStartDate.set('2026-10-01');
    component.filterEndDate.set('2026-10-15');
    component.filterCashierId.set('user-1');
    component.filterDiscrepancy.set('FALTANTE');
    component.filterShiftStatus.set('IN_REVIEW');

    component.applyShiftFilters();

    expect(historySpy).toHaveBeenCalledWith(
      expect.objectContaining({
        startDate: '2026-10-01',
        endDate: '2026-10-15',
        cashierId: 'user-1',
        discrepancyType: 'FALTANTE',
        status: 'IN_REVIEW',
        limit: 100,
      })
    );
  });

  it('debe abrir y cerrar el modal de detalle exhaustivo de turno', () => {
    expect(component.isDetailModalOpen()).toBe(false);
    expect(component.selectedShiftForDetail()).toBeNull();

    component.openShiftDetail('shift-123');
    expect(component.isDetailModalOpen()).toBe(true);
    expect(component.selectedShiftForDetail()).toBe('shift-123');

    component.closeShiftDetail();
    expect(component.isDetailModalOpen()).toBe(false);
    expect(component.selectedShiftForDetail()).toBeNull();
  });

  it('debe exportar la lista de turnos a CSV', () => {
    const clickSpy = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockReturnValue();

    component.exportShiftsListCsv();

    expect(clickSpy).toHaveBeenCalled();
    clickSpy.mockRestore();
  });

  it('debe limpiar los filtros al invocar clearShiftFilters', () => {
    const historySpy = vi.spyOn(financeService, 'loadShiftsHistory');

    component.filterStartDate.set('2026-10-01');
    component.filterEndDate.set('2026-10-15');
    component.filterCashierId.set('user-1');
    component.filterDiscrepancy.set('SOBRANTE');
    component.filterShiftStatus.set('CLOSED');
    component.searchShiftQuery.set('cajero');

    component.clearShiftFilters();

    expect(component.filterStartDate()).toBe('');
    expect(component.filterEndDate()).toBe('');
    expect(component.filterCashierId()).toBe('ALL');
    expect(component.filterDiscrepancy()).toBe('ALL');
    expect(component.filterShiftStatus()).toBe('ALL');
    expect(component.searchShiftQuery()).toBe('');
    expect(historySpy).toHaveBeenCalled();
  });

  describe('Diferenciación Resumen vs Ver Detalle (TASK-717)', () => {
    it('debe abrir el modal responsivo sintetizado al invocar viewShiftSummary', () => {
      const summarySpy = vi.spyOn(financeService, 'getShiftSummary').mockReturnValue(of({
        shiftId: 'shift-1',
        totalCashSales: 150,
        totalCardSales: 50,
        totalOtherSales: 20,
        totalCashExpenses: 25,
        totalRefunds: 0,
      } as unknown as CashShiftSummaryDto));

      component.viewShiftSummary(mockShift);

      expect(component.isSummaryModalOpen()).toBe(true);
      expect(component.selectedHistoricalShift()).toEqual(mockShift);
      expect(summarySpy).toHaveBeenCalledWith('shift-1');
      // La vista completa no debe abrirse en el click de Resumen
      expect(component.selectedShiftForFullView()).toBeNull();
    });

    it('debe abrir ShiftSalesDetailViewComponent a pantalla completa al invocar openFullShiftDetail', () => {
      component.openFullShiftDetail('shift-1');

      expect(component.selectedShiftForFullView()).toBe('shift-1');
    });

    it('debe volver a Finanzas conservando filtros al invocar closeFullShiftDetail', () => {
      component.filterCashierId.set('user-1');
      component.filterDiscrepancy.set('FALTANTE');
      component.openFullShiftDetail('shift-1');

      expect(component.selectedShiftForFullView()).toBe('shift-1');

      component.closeFullShiftDetail();

      expect(component.selectedShiftForFullView()).toBeNull();
      // Los filtros se conservan intactos
      expect(component.filterCashierId()).toBe('user-1');
      expect(component.filterDiscrepancy()).toBe('FALTANTE');
    });
  });

  describe('Jornadas Operativas de Sucursal y Consolidación (TASK-812)', () => {
    it('debe detectar incompatibilidad cliente cuando dos menús comparten plato o combo y permitir menús disjuntos', () => {
      component.activeTab.set('sessions');
      component.openOpenSessionModal();
      fixture.detectChanges();

      // Pre-sugiere hoy (m-am) sin tocar configuración semanal
      expect(component.selectedSessionMenuIds()).toEqual(['m-am']);

      // Combinar con Menú Cena (disjunto) -> válido
      component.toggleSessionMenuSelection('m-pm-compat');
      expect(component.selectedSessionMenuOverlaps()).toEqual([]);

      // Agregar Menú Solapado (comparte dish-1 con m-am) -> Menú incompatible
      component.toggleSessionMenuSelection('m-overlap');
      fixture.detectChanges();
      expect(component.selectedSessionMenuOverlaps().length).toBeGreaterThan(0);
      const alert = fixture.nativeElement.querySelector('[data-testid="session-menu-overlap-warning"]');
      expect(alert?.textContent).toContain('Lista de ventas incompatible');
    });

    it('debe bloquear cierre si hay turnos OPEN y abrir el modal consolidado al cerrar una jornada sin turnos abiertos', () => {
      const openSessionOverview: ServiceSessionOverviewDto = {
        session: {
          id: 'sess-open-1',
          tenantId: 'tenant-1',
          branchId: 'branch-1',
          serviceDate: '2026-11-21',
          menuMode: 'DAILY_MENU',
          dailyMenuId: 'm-am',
          dailyMenuName: 'Menú Desayuno + Menú Cena',
          menuIds: ['m-am', 'm-pm-compat'],
          menuNames: ['Menú Desayuno', 'Menú Cena'],
          status: 'ACTIVE',
          createdAt: '2026-11-21T08:00:00Z',
        },
        shifts: [mockShift],
        openShiftsCount: 1,
        closedShiftsCount: 0,
        totalInitialCash: 200,
        totalCashSales: 150,
        totalCardSales: 50,
        totalOtherSales: 20,
        totalCashExpenses: 25,
        totalCashRefunds: 0,
        totalExpectedCash: 325,
        totalActualCash: 0,
        totalDifference: 0,
      };

      const closeSpy = vi.spyOn(financeService, 'closeServiceSession');
      component.closeAndConsolidateSession(openSessionOverview);
      expect(closeSpy).not.toHaveBeenCalled();
      expect(component.feedbackMessage()?.type).toBe('error');

      const closedReadyOverview: ServiceSessionOverviewDto = {
        ...openSessionOverview,
        openShiftsCount: 0,
        closedShiftsCount: 2,
        totalActualCash: 500,
        totalDifference: 15,
      };
      closeSpy.mockReturnValue(of({
        ...closedReadyOverview,
        session: { ...closedReadyOverview.session, status: 'CLOSED' },
      }));

      component.closeAndConsolidateSession(closedReadyOverview);
      fixture.detectChanges();

      expect(closeSpy).toHaveBeenCalledWith('sess-open-1');
      expect(component.consolidatedSessionOverview()?.closedShiftsCount).toBe(2);
      expect(component.consolidatedSessionOverview()?.totalDifference).toBe(15);
      expect(fixture.nativeElement.querySelector('[data-testid="session-consolidation-modal"]')).toBeTruthy();
    });

    it('debe mostrar desglose real por cada método de pago en el cierre/consolidado de jornada (TASK-1002)', () => {
      const overviewWithBreakdown: ServiceSessionOverviewDto = {
        session: {
          id: 'sess-mix-1',
          tenantId: 'tenant-1',
          branchId: 'branch-1',
          serviceDate: '2026-12-08',
          menuMode: 'FULL_CATALOG',
          status: 'IN_REVIEW',
          createdAt: '2026-12-08T08:00:00Z',
        },
        shifts: [],
        openShiftsCount: 0,
        closedShiftsCount: 1,
        totalInitialCash: 200,
        totalCashSales: 400,
        totalCardSales: 100,
        totalOtherSales: 150,
        totalCashExpenses: 20,
        totalCashRefunds: 0,
        totalExpectedCash: 580,
        totalActualCash: 580,
        totalDifference: 0,
        salesByPaymentMethod: {
          CASH: 400,
          QR: 90,
          CARD: 100,
          TRANSFER: 60,
        },
      };

      component.openSessionConsolidationModal(overviewWithBreakdown);
      fixture.detectChanges();

      const breakdown = document.body.querySelector('[data-testid="session-payment-breakdown"]') as HTMLElement;
      expect(breakdown).toBeTruthy();
      expect(breakdown.textContent).toContain('400.00');
      expect(breakdown.textContent).toContain('90.00');
      expect(breakdown.textContent).toContain('100.00');
      expect(breakdown.textContent).toContain('60.00');
    });

    it('migra Jornada, Gasto, Apertura de Turno y Consolidado a <app-drawer> relativo manteniendo Cierre Ciego en <app-modal> y usa vocabulario Lista(s) de Ventas (TASK-1054)', () => {
      component.openOpenShiftModal();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-open-shift-drawer app-drawer')).toBeTruthy();
      component.closeOpenShiftModal();

      component.openNewExpenseModal();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('app-drawer[data-testid="new-expense-drawer"]')).toBeTruthy();
      component.closeNewExpenseModal();

      component.openOpenSessionModal();
      fixture.detectChanges();
      const sessionDrawer = fixture.nativeElement.querySelector('app-drawer[data-testid="open-session-drawer"]') as HTMLElement;
      expect(sessionDrawer).toBeTruthy();
      expect(sessionDrawer.textContent).toContain('Lista(s) de Ventas');
      expect(sessionDrawer.textContent).toContain('Crear / Editar Listas de Venta');
      expect(sessionDrawer.textContent).not.toContain('Menú(s) del Día');
      component.closeOpenSessionModal();
    });
  });
});
