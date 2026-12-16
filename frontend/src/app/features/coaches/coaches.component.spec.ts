import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { CoachesComponent } from './coaches.component';
import { CoachesService } from '../../core/services/coaches.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { NotificationService } from '../../core/services/notification.service';

describe('CoachesComponent (TASK-1009 / PB-104)', () => {
  const sampleCoaches = [
    {
      id: 'coach-1',
      tenantId: 't1',
      branchId: 'b1',
      fullName: 'Coach Valeria Ríos',
      specialty: 'CrossFit',
      scheduleMode: 'MIXED' as const,
      commissionType: 'PERCENTAGE' as const,
      commissionValue: 25,
      baseSalary: 1800,
      status: 'ACTIVE' as const,
    },
  ];

  const sampleCommissions = [
    {
      id: 'comm-1',
      tenantId: 't1',
      branchId: 'b1',
      coachId: 'coach-1',
      coachName: 'Coach Valeria Ríos',
      entryDate: '2026-12-08',
      sourceType: 'SESSION' as const,
      customerName: 'Mateo Morales',
      serviceName: 'Sesión Funcional',
      grossAmount: 200,
      commissionRateOrFixed: 25,
      commissionAmount: 50,
      settlementStatus: 'PENDING' as const,
    },
  ];

  const coachesServiceMock = {
    listCoaches: vi.fn().mockReturnValue(of(sampleCoaches)),
    createCoach: vi.fn().mockReturnValue(of(sampleCoaches[0])),
    updateCoach: vi.fn().mockReturnValue(of(sampleCoaches[0])),
    updateStatus: vi.fn().mockReturnValue(of({ ...sampleCoaches[0], status: 'INACTIVE' })),
    getCoachLifecycleImpact: vi.fn().mockReturnValue(
      of({
        entityType: 'COACH',
        entityId: 'coach-1',
        entityName: 'Coach Valeria Ríos',
        action: 'DELETE',
        canProceed: false,
        blockers: [{ code: 'PENDING_COMMISSIONS', message: 'Tiene 1 comisión PENDING.' }],
        strictDependents: [],
        compatibleDependents: [],
        warnings: [],
        availableResolutions: [],
        hasLinkedInventory: false,
      })
    ),
    deleteCoach: vi.fn().mockReturnValue(of(void 0)),
    listCommissions: vi.fn().mockReturnValue(of(sampleCommissions)),
    recordCommission: vi.fn().mockReturnValue(of(sampleCommissions[0])),
    settleCommissions: vi.fn().mockReturnValue(of([{ ...sampleCommissions[0], settlementStatus: 'PAID' }])),
    voidCommission: vi.fn().mockReturnValue(of({ ...sampleCommissions[0], settlementStatus: 'VOIDED' })),
    getSettlementSummary: vi.fn().mockReturnValue(of([])),
  };

  beforeEach(async () => {
    vi.clearAllMocks();
    await TestBed.configureTestingModule({
      imports: [CoachesComponent],
      providers: [
        provideRouter([]),
        { provide: CoachesService, useValue: coachesServiceMock },
        { provide: BranchContextService, useValue: { activeBranchId: () => 'b1' } },
        { provide: NotificationService, useValue: { success: vi.fn(), warning: vi.fn(), error: vi.fn() } },
      ],
    }).compileComponents();
  });

  it('carga directorio de coaches, muestra KPIs y abre drawer de creación', () => {
    const fixture = TestBed.createComponent(CoachesComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Coach Valeria Ríos');
    expect(fixture.nativeElement.querySelector('[data-testid="coaches-kpis"]')?.textContent).toContain('50.00');

    const newBtnHost = fixture.nativeElement.querySelector('[data-testid="new-coach-btn"]');
    const newBtn = newBtnHost?.querySelector('button') ?? newBtnHost;
    newBtn.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.coachDrawerOpen()).toBe(true);
  });

  it('permite alternar a Comisiones, registrar comisión y liquidar en lote', () => {
    const fixture = TestBed.createComponent(CoachesComponent);
    fixture.detectChanges();

    const commTabBtn = fixture.nativeElement.querySelector('[data-testid="coaches-tab-commissions"]') as HTMLButtonElement;
    commTabBtn.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Sesión Funcional');

    const settleBtnHost = fixture.nativeElement.querySelector('[data-testid="settle-commission-btn-comm-1"]');
    const settleBtn = settleBtnHost?.querySelector('button') ?? settleBtnHost;
    settleBtn.click();

    expect(coachesServiceMock.settleCommissions).toHaveBeenCalledWith({
      entryIds: ['comm-1'],
      notes: 'Liquidación registrada desde módulo de Coaches',
    });
  });

  it('usa sidepanel pageDrawer con cierre funcional, pasos colapsables y paginación en tablas (TASK-1017)', () => {
    const manyCoaches = Array.from({ length: 12 }, (_, idx) => ({
      ...sampleCoaches[0],
      id: `coach-${idx + 1}`,
      fullName: `Coach ${idx + 1}`,
    }));
    const manyComms = Array.from({ length: 12 }, (_, idx) => ({
      ...sampleCommissions[0],
      id: `comm-${idx + 1}`,
      serviceName: `Sesión ${idx + 1}`,
    }));
    coachesServiceMock.listCoaches.mockReturnValue(of(manyCoaches));
    coachesServiceMock.listCommissions.mockReturnValue(of(manyComms));

    const fixture = TestBed.createComponent(CoachesComponent);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="coaches-pagination"]')).toBeTruthy();

    const newBtnHost = fixture.nativeElement.querySelector('[data-testid="new-coach-btn"]');
    ((newBtnHost?.querySelector('button') ?? newBtnHost) as HTMLButtonElement).click();
    fixture.detectChanges();

    const drawerEl = fixture.nativeElement.querySelector('app-drawer[data-testid="coach-drawer"]');
    expect(drawerEl?.hasAttribute('pageDrawer')).toBe(true);

    const step1 = fixture.nativeElement.querySelector('[data-testid="coach-step-1-header"]') as HTMLButtonElement;
    const step2 = fixture.nativeElement.querySelector('[data-testid="coach-step-2-header"]') as HTMLButtonElement;
    expect(step1.getAttribute('aria-expanded')).toBe('true');
    step2.click();
    fixture.detectChanges();
    expect(step1.getAttribute('aria-expanded')).toBe('false');
    expect(step2.getAttribute('aria-expanded')).toBe('true');

    const closeBtn = fixture.nativeElement.querySelector('[data-testid="ui-drawer-close-btn"]') as HTMLButtonElement;
    closeBtn.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.coachDrawerOpen()).toBe(false);

    const commTabBtn = fixture.nativeElement.querySelector('[data-testid="coaches-tab-commissions"]') as HTMLButtonElement;
    commTabBtn.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="commissions-pagination"]')).toBeTruthy();
  });

  it('evalúa impacto pre-vuelo en Coach al intentar archivar y ejecuta deleteCoach al confirmar sin bloqueos', () => {
    const fixture = TestBed.createComponent(CoachesComponent);
    fixture.detectChanges();

    const archiveBtn = fixture.nativeElement.querySelector('[data-testid="archive-coach-btn-coach-1"]') as HTMLButtonElement;
    expect(archiveBtn).toBeTruthy();
    archiveBtn.click();
    fixture.detectChanges();

    expect(coachesServiceMock.getCoachLifecycleImpact).toHaveBeenCalledWith('coach-1', 'DELETE');
    expect(fixture.componentInstance.lifecycleModalOpen()).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Tiene 1 comisión PENDING.');

    fixture.componentInstance.lifecycleImpact.set({
      entityType: 'COACH',
      entityId: 'coach-1',
      entityName: 'Coach Valeria Ríos',
      action: 'DELETE',
      canProceed: true,
      blockers: [],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [],
      hasLinkedInventory: false,
    });
    fixture.componentInstance.confirmCoachLifecycle();
    expect(coachesServiceMock.deleteCoach).toHaveBeenCalledWith('coach-1');
  });
});
