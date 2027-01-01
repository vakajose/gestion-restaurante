import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of } from 'rxjs';
import { FinanceComponent } from './finance.component';
import { FinanceService } from '../../core/services/finance.service';
import { CatalogService } from '../../core/services/catalog.service';
import { ReplenishmentService } from '../../core/services/replenishment.service';
import { AuthService } from '../../core/services/auth.service';
import { CashShiftDto, ServiceSessionOverviewDto, ShiftAuthorizationDto } from '../../core/models/finance.models';
import { DailyMenuDto } from '../../core/models/catalog.models';
import { todayInTimezone } from '../../shared/utils/business-date.utils';

const today = todayInTimezone('America/La_Paz');
const todayNoon = new Date(`${today}T16:00:00Z`).toISOString();

function shiftOf(id: string, overrides: Partial<CashShiftDto> = {}): CashShiftDto {
  return {
    id,
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    openedBy: `user-${id}`,
    openedByName: `Cajero ${id}`,
    openedAt: todayNoon,
    closedAt: todayNoon,
    initialCash: 100,
    totalCashSales: 150,
    totalCardSales: 50,
    totalOtherSales: 0,
    totalCashExpenses: 0,
    expectedCash: 250,
    actualCash: 250,
    difference: 0,
    status: 'IN_REVIEW',
    sharingMode: 'INDIVIDUAL',
    ...overrides,
  };
}

function sessionOf(id: string, shifts: CashShiftDto[], overrides: Partial<ServiceSessionOverviewDto['session']> = {}): ServiceSessionOverviewDto {
  return {
    session: {
      id,
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      serviceDate: today,
      menuMode: 'DAILY_MENU',
      menuIds: ['m-am'],
      menuNames: ['Menú Desayuno'],
      status: 'ACTIVE',
      createdAt: todayNoon,
      ...overrides,
    },
    configuredByName: 'Carla',
    shifts,
    openShiftsCount: shifts.filter((s) => s.status === 'OPEN' || s.status === 'CLOSING').length,
    closedShiftsCount: shifts.length,
    totalInitialCash: 100,
    totalCashSales: 400,
    totalCardSales: 100,
    totalOtherSales: 150,
    totalCashExpenses: 0,
    totalCashRefunds: 0,
    totalExpectedCash: 500,
    totalActualCash: 500,
    totalDifference: 0,
    salesByPaymentMethod: { CASH: 400, QR: 90, CARD: 100, TRANSFER: 60 },
  };
}

const authorization = (id: string, overrides: Partial<ShiftAuthorizationDto> = {}): ShiftAuthorizationDto => ({
  id,
  tenantId: 'tenant-1',
  branchId: 'branch-1',
  requestType: 'EXPENSE',
  requestedBy: 'user-9',
  requestedByName: 'Ana',
  amount: 30,
  status: 'PENDING',
  justification: `Gasto ${id}`,
  createdAt: todayNoon,
  ...overrides,
});

const menu = (id: string, name: string, dishId: string): DailyMenuDto => ({
  id,
  name,
  priceMode: 'INDIVIDUAL_ITEMS',
  isActive: true,
  isTemplate: true,
  items: [
    { id: `item-${id}`, dishId, dishName: 'Café', dishCode: 'CAF', suggestedQuota: 1, sortOrder: 1, allowIndividualSale: true, isUnlimited: false },
  ],
  comboIds: [],
});

describe('FinanceComponent · Supervisión de Ventas (TASK-1128)', () => {
  let fixture: ComponentFixture<FinanceComponent>;
  let finance: FinanceService;

  const balanced = shiftOf('a');
  const short = shiftOf('b', { difference: -40, actualCash: 210 });
  const older = shiftOf('c', { openedAt: '2026-01-05T16:00:00Z', difference: 5 });

  let history: CashShiftDto[];
  let sessions: ServiceSessionOverviewDto[];
  let authorizations: ShiftAuthorizationDto[];

  beforeEach(() => {
    history = [balanced, short, older];
    sessions = [sessionOf('sess-1', [balanced, short])];
    authorizations = [];
  });

  function open(tab?: string): void {
    TestBed.configureTestingModule({
      imports: [FinanceComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: of(convertToParamMap(tab ? { tab } : {})) } },
        {
          provide: CatalogService,
          useValue: {
            getDailyMenus: vi.fn().mockReturnValue(of([menu('m-am', 'Desayuno', 'd-1'), menu('m-dup', 'Solapado', 'd-1')])),
            getSuggestedMenu: vi.fn().mockReturnValue(of({ suggestedMenu: { id: 'm-am' } })),
            getCombos: vi.fn().mockReturnValue(of([])),
          },
        },
      ],
    });
    finance = TestBed.inject(FinanceService);
    TestBed.inject(AuthService).currentUser.set({
      id: 'user-1',
      username: 'admin',
      email: 'admin@test.com',
      role: 'ADMIN_TENANT',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
    });
    vi.spyOn(finance, 'getShiftsHistory').mockImplementation((filters) =>
      of(history.filter((s) => !filters?.status || s.status === filters.status))
    );
    vi.spyOn(finance, 'loadServiceSessions').mockImplementation(() => {
      finance.serviceSessions.set(sessions);
      return of(sessions);
    });
    vi.spyOn(finance, 'loadAuthorizations').mockImplementation(() => {
      finance.authorizations.set(authorizations);
      return of(authorizations);
    });
    vi.spyOn(finance, 'consolidateBalanced').mockReturnValue(of([balanced]));
    vi.spyOn(finance, 'closeServiceSession').mockReturnValue(
      of(sessionOf('sess-1', [balanced, short], { status: 'CLOSED' }))
    );
    vi.spyOn(finance, 'openServiceSession').mockReturnValue(of(sessionOf('sess-1', [])));
    vi.spyOn(finance, 'approveAuthorization').mockReturnValue(of(authorization('x', { status: 'APPROVED' })));
    vi.spyOn(finance, 'getShiftAuditDetail').mockReturnValue(
      of({ shift: short, cashSales: 0, cardSales: 0, qrSales: 0, transferSales: 0, orders: [], expenses: [], refunds: [], history: [] })
    );

    fixture = TestBed.createComponent(FinanceComponent);
    fixture.detectChanges();
  }

  const root = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const query = <T extends HTMLElement = HTMLElement>(testId: string): T | null =>
    root().querySelector<T>(`[data-testid="${testId}"]`);
  const text = (testId: string): string => (query(testId)?.textContent ?? '').replace(/\s+/g, ' ').trim();
  const rows = (testId: string): string[] =>
    Array.from(root().querySelectorAll(`[data-testid="${testId}"]`)).map((row) =>
      (row.textContent ?? '').replace(/\s+/g, ' ').trim()
    );
  function click(testId: string): void {
    query(testId)!.click();
    fixture.detectChanges();
  }

  it('entra en Jornadas y ya no abre turnos ni registra gastos', () => {
    open();

    const chips = rows('module-context-chips')[0];
    expect(chips).toContain('Jornadas');
    expect(chips).toContain('Turnos');
    expect(chips).toContain('Autorizaciones');
    expect(chips).not.toContain('Gastos');
    expect(query('jornadas-view')).toBeTruthy();
    expect(query('btn-open-shift')).toBeNull();
    expect(query('btn-new-expense')).toBeNull();
  });

  it('avisa los turnos de días anteriores sin revisar y lleva a Turnos', () => {
    open();

    expect(text('older-shifts-banner')).toContain('1 turno de días anteriores por revisar');
    click('btn-review-older');

    expect(query('shifts-view')).toBeTruthy();
  });

  it('dice qué falta para cerrar la jornada y no deja cerrarla mientras tanto', () => {
    sessions = [sessionOf('sess-1', [shiftOf('o', { status: 'OPEN', closedAt: undefined, difference: undefined }), short])];
    authorizations = [authorization('1'), authorization('2')];
    open();

    expect(text('today-session')).toContain('Abierta por Carla');
    expect(text('close-blockers')).toBe('Falta cerrar 1 turno y resolver 2 autorizaciones.');
    expect(query<HTMLButtonElement>('btn-close-session')!.disabled).toBe(true);
    expect(rows('today-shift-row')).toHaveLength(2);
    expect(rows('today-shift-row')[1]).toContain('Faltan Bs. 40.00');
  });

  it('antes de cerrar con turnos en revisión los lista y pide confirmación', () => {
    open();

    click('btn-close-session');
    expect(finance.closeServiceSession).not.toHaveBeenCalled();
    expect(rows('confirm-close-shift')).toHaveLength(2);
    expect(text('confirm-close-session')).toContain('quedan por revisar');

    click('btn-confirm-close-session');

    expect(finance.closeServiceSession).toHaveBeenCalledWith('sess-1');
    expect(text('session-consolidation-modal')).toContain('Turnos cerrados');
    expect(text('session-payment-breakdown')).toContain('90.00');
    expect(text('session-payment-breakdown')).toContain('60.00');
  });

  it('consolida solo los turnos cuadrados de la jornada', () => {
    open();

    click('btn-consolidate-balanced');

    expect(finance.consolidateBalanced).toHaveBeenCalledWith(['a']);
  });

  it('lista las jornadas anteriores con su estado', () => {
    sessions = [
      sessionOf('sess-1', []),
      sessionOf('sess-0', [older], { status: 'CLOSED', serviceDate: '2026-01-05' }),
    ];
    open();

    expect(rows('past-session-row')).toHaveLength(1);
    expect(rows('past-session-row')[0]).toContain('05/01/2026');
    expect(rows('past-session-row')[0]).toContain('Turnos por revisar');
  });

  it('sin jornada abierta ofrece abrirla y no deja combinar listas repetidas', () => {
    sessions = [];
    open();
    click('btn-open-service-session');

    expect(query('open-service-session-modal')).toBeTruthy();
    click('session-menu-option-m-dup');
    expect(text('session-menu-overlap-warning')).toContain('Lista de ventas incompatible');
    expect(query<HTMLButtonElement>('confirm-open-service-session-btn')!.disabled).toBe(true);

    click('session-menu-option-m-dup');
    click('confirm-open-service-session-btn');

    expect(finance.openServiceSession).toHaveBeenCalledWith(
      expect.objectContaining({ branchId: 'branch-1', menuMode: 'DAILY_MENU', menuIds: ['m-am'] })
    );
  });

  it('Turnos muestra lo que está en revisión con sus indicadores', () => {
    open('shifts');

    expect(finance.getShiftsHistory).toHaveBeenCalledWith(
      expect.objectContaining({ branchId: 'branch-1', status: 'IN_REVIEW' })
    );
    expect(rows('shift-row')).toHaveLength(3);
    expect(text('kpi-to-review')).toContain('3');
    expect(text('kpi-with-difference')).toContain('2');
    expect(text('kpi-shortage')).toContain('40.00');
    expect(text('kpi-surplus')).toContain('5.00');
    expect(text('btn-consolidate-filtered')).toContain('(1)');
  });

  it('un turno con diferencia en el mostrador no cuenta como cuadrado', () => {
    history = [
      shiftOf('a', { counter: { status: 'CONFIRMED', verified: true, productsWithDifference: 2 } }),
      shiftOf('d', { counter: { status: 'CONFIRMED', verified: true, productsWithDifference: 0 } }),
    ];
    open('shifts');

    expect(text('kpi-with-difference')).toContain('1');
    expect(text('btn-consolidate-filtered')).toContain('(1)');
    expect(rows('shift-counter-cell')[0]).toContain('2 producto(s) con diferencia');
    expect(rows('shift-counter-cell')[1]).toContain('Cuadrado');
  });

  it('filtra por diferencia y consolida los cuadrados que se ven', () => {
    open('shifts');
    const difference = query<HTMLSelectElement>('filter-difference')!;
    difference.value = 'SHORT';
    difference.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(rows('shift-row')).toHaveLength(1);
    expect(rows('shift-row')[0]).toContain('Cajero b');
    expect(query<HTMLButtonElement>('btn-consolidate-filtered')!.disabled).toBe(true);
  });

  it('revisar un turno abre el subnivel y permite volver', () => {
    open('shifts');

    (root().querySelectorAll('[data-testid="btn-review-shift"]')[1] as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(query('shift-review')).toBeTruthy();
    expect(text('module-context-extension-chip')).toContain('Turno de Cajero b');
    expect(text('module-context-extension-chip')).toContain('En revisión');
    expect(text('module-context-back-btn')).toContain('Volver a Turnos');

    click('module-context-back-btn');
    expect(query('shift-review')).toBeNull();
    expect(query('shifts-view')).toBeTruthy();
  });

  it('el enlace antiguo ?tab=sessions sigue llevando a Jornadas', () => {
    open('sessions');

    expect(query('jornadas-view')).toBeTruthy();
  });

  it('autorizar todas muestra la lista y el total, y deja fuera las devoluciones digitales', () => {
    authorizations = [
      authorization('1'),
      authorization('2', { amount: 12.5 }),
      authorization('3', {
        requestType: 'ORDER_CANCELLATION',
        payload: { refundMethod: 'DIGITAL', ticketNumber: '77' },
      }),
    ];
    open('authorizations');

    click('btn-approve-all');
    expect(rows('approve-all-item')).toHaveLength(2);
    expect(text('approve-all-total')).toContain('42.50');
    expect(text('approve-all-excluded')).toContain('1 devolución digital');

    click('btn-confirm-approve-all');

    expect(finance.approveAuthorization).toHaveBeenCalledTimes(2);
    expect(finance.approveAuthorization).toHaveBeenCalledWith('1', expect.any(String));
    expect(finance.approveAuthorization).toHaveBeenCalledWith('2', expect.any(String));
  });

  it('al abrir con reposición confirmada, abre la jornada y luego traslada', () => {
    sessions = [];
    open();
    const decide = vi
      .spyOn(TestBed.inject(ReplenishmentService), 'decide')
      .mockReturnValue(of({ status: 'DONE', products: 2, units: 8 }));

    fixture.componentInstance.openSession({
      menuMode: 'FULL_CATALOG', dailyMenuId: null, menuIds: [], notes: null, replenishment: 'CONFIRM',
    });

    expect(decide).toHaveBeenCalledWith('sess-1', 'branch-1', false);
    expect(finance.openServiceSession).not.toHaveBeenCalledWith(expect.objectContaining({ replenishment: 'CONFIRM' }));
  });

  it('muestra en la jornada abierta quién repuso, y deja reponer si quedó pendiente', () => {
    open();
    const replenishment = TestBed.inject(ReplenishmentService);
    vi.spyOn(replenishment, 'run').mockReturnValue(of({ status: 'SKIPPED', decidedByName: 'Ana', products: 0, units: 0 }));
    vi.spyOn(replenishment, 'preview').mockReturnValue(of({
      mode: 'REPLENISH', summaryThreshold: 20,
      counters: [{ counterId: 'c-1', name: 'Mostrador', lines: [] }],
    }));
    fixture.componentInstance.reload();
    fixture.detectChanges();

    expect(text('session-replenishment')).toContain('Sin reponer');
    click('btn-replenish-now');
    expect(query('session-replenish-btn')).toBeTruthy();
  });
});

