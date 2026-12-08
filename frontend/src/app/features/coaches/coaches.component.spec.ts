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
});
