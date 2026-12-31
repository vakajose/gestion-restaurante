import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FinanceService } from './finance.service';
import { AuthService } from './auth.service';
import { CashShiftDto, ExpenseDto } from '../models/finance.models';

describe('FinanceService', () => {
  let service: FinanceService;
  let httpMock: HttpTestingController;

  const mockShift: CashShiftDto = {
    id: 'shift-123',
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

  const mockExpense: ExpenseDto = {
    id: 'exp-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    cashShiftId: 'shift-123',
    expenseType: 'DAILY_OPERATIONAL',
    description: 'Servilletas',
    amount: 25,
    paidFromCashDrawer: true,
    approvalStatus: 'PENDING_APPROVAL',
    expenseDate: '2026-10-01',
    createdBy: 'user-1',
    createdAt: '2026-10-01T11:00:00Z',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        FinanceService,
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: {
            currentUser: () => ({ branchId: 'branch-1', id: 'user-1', role: 'ADMIN_TENANT' }),
          },
        },
      ],
    });

    service = TestBed.inject(FinanceService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('debe crearse correctamente', () => {
    expect(service).toBeTruthy();
    expect(service.currentShift()).toBeNull();
    expect(service.hasOpenShift()).toBe(false);
  });

  it('debe cargar el turno actual vía GET /shifts/current', () => {
    service.loadCurrentShift('branch-1').subscribe((shift) => {
      expect(shift).toEqual(mockShift);
      expect(service.currentShift()).toEqual(mockShift);
      expect(service.hasOpenShift()).toBe(true);
      expect(service.expectedDrawerCash()).toBe(325);
    });

    const req = httpMock.expectOne('/api/v1/finance/shifts/current?branchId=branch-1');
    expect(req.request.method).toBe('GET');
    req.flush(mockShift);
  });

  it('debe abrir un nuevo turno vía POST /shifts/open', () => {
    service.openShift({ branchId: 'branch-1', initialCash: 200 }).subscribe((shift) => {
      expect(shift.id).toBe('shift-123');
      expect(service.currentShift()?.id).toBe('shift-123');
    });

    const req = httpMock.expectOne('/api/v1/finance/shifts/open');
    expect(req.request.method).toBe('POST');
    req.flush(mockShift);
  });

  it('inicia el cierre, guarda el avance y confirma el conteo', () => {
    service.currentShift.set(mockShift);
    service.activeShifts.set([mockShift]);
    const url = '/api/v1/finance/shifts/shift-123';
    const closing = { ...mockShift, status: 'CLOSING' as const, expectedCash: undefined };

    service.startClosing('shift-123').subscribe();
    httpMock.expectOne({ method: 'POST', url: `${url}/closing` }).flush(closing);
    expect(service.hasOpenShift()).toBe(false);
    expect(service.isShiftClosing()).toBe(true);
    expect(service.expectedDrawerCash()).toBeNull();

    service.saveClosing('shift-123', { actualCash: 300, notes: 'x' }).subscribe();
    httpMock.expectOne({ method: 'PUT', url: `${url}/closing` }).flush({ ...closing, actualCash: 300 });
    expect(service.currentShift()?.actualCash).toBe(300);

    service.closeShift('shift-123', { actualCash: 325 }).subscribe();
    httpMock.expectOne({ method: 'POST', url: `${url}/close` }).flush({ ...closing, status: 'IN_REVIEW', difference: 0 });
    expect(service.currentShift()).toBeNull();
    expect(service.activeShifts()).toEqual([]);
  });

  it('cancelar el cierre deja el turno abierto y envía el motivo', () => {
    service.currentShift.set({ ...mockShift, status: 'CLOSING' });
    service.cancelClosing('shift-123', 'Se retiró').subscribe();
    const req = httpMock.expectOne('/api/v1/finance/shifts/shift-123/closing/cancel');
    expect(req.request.body).toEqual({ reason: 'Se retiró' });
    req.flush(mockShift);
    expect(service.hasOpenShift()).toBe(true);
  });

  it('devuelve y reabre turnos con su motivo', () => {
    service.shifts.set([{ ...mockShift, status: 'IN_REVIEW' }]);
    service.returnShift('shift-123', 'Contar de nuevo').subscribe();
    const back = httpMock.expectOne('/api/v1/finance/shifts/shift-123/return');
    expect(back.request.body).toEqual({ reason: 'Contar de nuevo' });
    back.flush({ ...mockShift, status: 'RETURNED' });
    expect(service.shifts()[0].status).toBe('RETURNED');

    service.reopenShift('shift-123', 'Faltó un gasto').subscribe();
    const reopen = httpMock.expectOne('/api/v1/finance/shifts/shift-123/reopen');
    expect(reopen.request.body).toEqual({ reason: 'Faltó un gasto' });
    reopen.flush({ ...mockShift, status: 'IN_REVIEW' });
  });

  it('debe registrar y aprobar un gasto de caja chica', () => {
    service.createExpense({
      branchId: 'branch-1',
      expenseType: 'DAILY_OPERATIONAL',
      description: 'Servilletas',
      amount: 25,
      paidFromCashDrawer: true,
    }).subscribe((exp) => {
      expect(exp.description).toBe('Servilletas');
      expect(service.expenses().length).toBe(1);
      expect(service.pendingApprovalCount()).toBe(1);
    });

    const reqCreate = httpMock.expectOne('/api/v1/finance/expenses');
    expect(reqCreate.request.method).toBe('POST');
    reqCreate.flush(mockExpense);

    // Aprobar gasto
    const approved = { ...mockExpense, approvalStatus: 'APPROVED' as const };
    service.approveExpense('exp-1', { status: 'APPROVED' }).subscribe((exp) => {
      expect(exp.approvalStatus).toBe('APPROVED');
      expect(service.pendingApprovalCount()).toBe(0);
      expect(service.totalApprovedExpenses()).toBe(25);
    });

    const reqApprove = httpMock.expectOne('/api/v1/finance/expenses/exp-1/approve');
    expect(reqApprove.request.method).toBe('POST');
    reqApprove.flush(approved);
  });
});
