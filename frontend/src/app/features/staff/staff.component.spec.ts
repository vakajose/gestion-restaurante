import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { StaffComponent } from './staff.component';
import { StaffService } from '../../core/services/staff.service';
import { SchedulingService } from '../../core/services/scheduling.service';
import { CompensationService } from '../../core/services/compensation.service';
import { UserService } from '../../core/services/user.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { StaffMemberDto } from '../../core/models/staff.models';
import { CalendarShiftDto, DisciplineDto } from '../../core/models/scheduling.models';
import {
  CompensationPolicyDto,
  StaffEvaluationSnapshotDto,
  StaffPolicyAssignmentDto,
  StaffSettlementBatchDto,
} from '../../core/models/compensation.models';
import { LifecycleImpactDto } from '../../core/models/lifecycle.models';
import { AttributionService } from '../../core/services/attribution.service';

describe('StaffComponent (TASK-1061 / TASK-1071)', () => {
  let fixture: ComponentFixture<StaffComponent>;
  let component: StaffComponent;

  const mockStaff: StaffMemberDto = {
    id: 'staff-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    branchName: 'Sede Central',
    userId: 'user-1',
    linkedUsername: 'vrojas',
    fullName: 'Valeria Rojas',
    documentNumber: '8822114',
    phone: '70123456',
    email: 'valeria@gym.com',
    staffCategory: 'COACH',
    staffCategoryLabel: 'Instructor / Coach',
    engagementType: 'INTERNAL',
    engagementTypeLabel: 'Personal interno',
    specialtySummary: 'Funcional y Musculación',
    status: 'ACTIVE',
    statusLabel: 'Activo',
  };

  const mockDiscipline: DisciplineDto = {
    id: 'disc-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    name: 'Musculación Abierta',
    colorHex: '#2563EB',
    icon: 'fitness',
    disciplineMode: 'OPEN_AREA',
    disciplineModeLabel: 'Área abierta',
    isDefaultOpen: true,
    status: 'ACTIVE',
    statusLabel: 'Activo',
  };

  const mockCalendarShift: CalendarShiftDto = {
    shiftKey: 'tpl:tpl-1:2026-12-14',
    templateId: 'tpl-1',
    occurrenceId: 'occ-1',
    branchId: 'branch-1',
    title: 'Turno Mañana',
    shiftDate: '2026-12-14',
    startTime: '06:00:00',
    endTime: '10:00:00',
    disciplineId: 'disc-1',
    disciplineName: 'Musculación Abierta',
    disciplineColor: '#2563EB',
    disciplineMode: 'OPEN_AREA',
    isDefaultOpen: true,
    assignedStaffId: 'staff-1',
    assignedStaffName: 'Valeria Rojas',
    coverageStatus: 'SUBSTITUTED',
    coverageStatusLabel: 'Suplencia',
    hasOverlap: true,
    overlappingCount: 2,
    overlapReasons: ['COACH_CONFLICT'],
    adHoc: false,
  };

  const mockCatalogPolicy: CompensationPolicyDto = {
    id: 'pol-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    name: 'Coach 40% Sesiones Efectivas',
    compensationMode: 'SUBSCRIPTION_SESSION_SHARE',
    compensationModeLabel: 'Participación sobre valor de sesión',
    rateAmount: 40,
    config: { sessionValuationBasis: 'EFFECTIVE_ATTENDANCES', workingDaysDivisor: null },
    active: true,
    activeAssignmentsCount: 1,
  };

  const mockAssignment: StaffPolicyAssignmentDto = {
    id: 'assign-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    staffMemberId: 'staff-1',
    staffMemberName: 'Valeria Rojas',
    disciplineId: null,
    disciplineName: 'Contrato general (todas las disciplinas)',
    policyId: 'pol-1',
    policyName: 'Coach 40% Sesiones Efectivas',
    compensationMode: 'SUBSCRIPTION_SESSION_SHARE',
    compensationModeLabel: 'Participación sobre valor de sesión',
    rateAmount: 40,
    config: { sessionValuationBasis: 'EFFECTIVE_ATTENDANCES', workingDaysDivisor: null },
    effectiveFrom: '2026-12-01',
    effectiveUntil: null,
    current: true,
  };

  const mockEvaluation: StaffEvaluationSnapshotDto = {
    branchId: 'branch-1',
    staffMemberId: 'staff-1',
    staffMemberName: 'Valeria Rojas',
    fromDate: '2026-12-01',
    toDate: '2026-12-15',
    dedupWindowMinutes: 60,
    attendanceEnforcementMode: 'OPEN_BY_SCHEDULE',
    attendanceEnforcementLabel: 'Abierto por calendario (con excepciones)',
    shiftsCoveredCount: 3,
    hoursWorked: 12,
    validAttendancesCount: 10,
    uniqueCustomersCount: 6,
    rawCheckInsCount: 12,
    hadOverlaps: false,
    appliedMode: 'SUBSCRIPTION_SESSION_SHARE',
    appliedModeLabel: 'Participación sobre valor de sesión',
    suggestedAmount: 80,
    appliedPolicyId: 'pol-1',
    appliedPolicyName: 'Coach 40% Sesiones Efectivas',
    appliedRateAmount: 40,
    appliedPolicyConfig: { sessionValuationBasis: 'EFFECTIVE_ATTENDANCES', workingDaysDivisor: null },
    activeAssignments: [mockAssignment],
    suggestedNextFromDate: '2026-12-16',
    hasOverlappingSettlement: false,
    totalSessionValue: 200,
    planBreakdown: [
      {
        planId: 'plan-1',
        planName: 'Mensualidad Libre',
        planModeLabel: 'Por duración',
        validAttendances: 9,
        uniqueCustomers: 5,
        courtesy: false,
        catalogFallbackUsed: false,
        sessionReferenceValueMin: 20,
        sessionReferenceValueMax: 25,
        totalSessionValue: 200,
        percentageApplied: 40,
        calculatedCompensation: 80,
      },
      {
        planId: 'plan-free',
        planName: 'Prueba Gratuita',
        planModeLabel: 'Paquete de sesiones',
        validAttendances: 1,
        uniqueCustomers: 1,
        courtesy: true,
        catalogFallbackUsed: false,
        sessionReferenceValueMin: 0,
        sessionReferenceValueMax: 0,
        totalSessionValue: 0,
        percentageApplied: 40,
        calculatedCompensation: 0,
      },
    ],
    shiftPlanBreakdown: [
      {
        shiftKey: 'tpl:tpl-1:2026-12-14',
        shiftDate: '2026-12-14',
        timeRangeLabel: '06:00 - 10:00',
        disciplineId: 'disc-1',
        disciplineName: 'Musculación Abierta',
        policyName: 'Coach 40% Sesiones Efectivas',
        appliedMode: 'SUBSCRIPTION_SESSION_SHARE',
        appliedModeLabel: 'Participación sobre valor de sesión',
        validAttendances: 10,
        uniqueCustomers: 6,
        totalSessionValue: 200,
        calculatedCompensation: 80,
        overlapWarning: false,
        byPlan: [
          {
            planId: 'plan-1',
            planName: 'Mensualidad Libre',
            planModeLabel: 'Por duración',
            validAttendances: 9,
            uniqueCustomers: 5,
            courtesy: false,
            catalogFallbackUsed: false,
            sessionReferenceValueMin: 20,
            sessionReferenceValueMax: 25,
            totalSessionValue: 200,
            percentageApplied: 40,
            calculatedCompensation: 80,
          },
          {
            planId: 'plan-free',
            planName: 'Prueba Gratuita',
            planModeLabel: 'Por sesiones',
            validAttendances: 1,
            uniqueCustomers: 1,
            courtesy: true,
            catalogFallbackUsed: false,
            sessionReferenceValueMin: 0,
            sessionReferenceValueMax: 0,
            totalSessionValue: 0,
            percentageApplied: 40,
            calculatedCompensation: 0,
          },
        ],
      },
    ],
    lines: [
      {
        shiftKey: 'tpl:tpl-1:2026-12-14',
        branchId: 'branch-1',
        shiftDate: '2026-12-14',
        startTime: '06:00:00',
        endTime: '10:00:00',
        timeRangeLabel: '06:00 - 10:00',
        disciplineId: 'disc-1',
        disciplineName: 'Musculación Abierta',
        disciplineMode: 'OPEN_AREA',
        defaultOpenDiscipline: true,
        staffMemberId: 'staff-1',
        staffMemberName: 'Valeria Rojas',
        coverageStatus: 'COVERED',
        coverageStatusLabel: 'Cubierto',
        hoursWorked: 4,
        validAttendances: 10,
        uniqueCustomers: 6,
        rawCheckIns: 12,
        overlapWarning: false,
        suggestedAmount: 80,
      },
    ],
  };

  const mockBatch: StaffSettlementBatchDto = {
    id: 'batch-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    branchName: 'Sede Central',
    staffMemberId: 'staff-1',
    staffMemberName: 'Valeria Rojas',
    periodFrom: '2026-12-01',
    periodTo: '2026-12-15',
    shiftsCoveredCount: 3,
    hoursWorked: 12,
    validAttendancesCount: 10,
    uniqueCustomersCount: 6,
    hadOverlaps: false,
    dedupWindowMinutes: 60,
    calculatedAmount: 80,
    manualAdjustment: 30,
    finalAmount: 110,
    status: 'APPROVED',
    statusLabel: 'Pendiente de pago',
    policyId: 'pol-1',
    policyName: 'Coach 40% Sesiones Efectivas',
    appliedMode: 'SUBSCRIPTION_SESSION_SHARE',
    appliedModeLabel: 'Participación sobre valor de sesión',
    totalSessionValue: 200,
    planBreakdown: mockEvaluation.planBreakdown,
    shiftPlanBreakdown: mockEvaluation.shiftPlanBreakdown,
    items: [
      {
        id: 'item-bonus',
        settlementBatchId: 'batch-1',
        itemType: 'MANUAL_BONUS',
        itemTypeLabel: 'Bono manual',
        disciplineName: 'Bono puntualidad',
        hoursWorked: 0,
        validAttendances: 0,
        uniqueCustomers: 0,
        overlapWarning: false,
        suggestedAmount: 0,
        finalAmount: 50,
        notes: 'Bono puntualidad',
      },
      {
        id: 'item-ded',
        settlementBatchId: 'batch-1',
        itemType: 'MANUAL_DEDUCTION',
        itemTypeLabel: 'Descuento manual',
        disciplineName: 'Adelanto',
        hoursWorked: 0,
        validAttendances: 0,
        uniqueCustomers: 0,
        overlapWarning: false,
        suggestedAmount: 0,
        finalAmount: -20,
        notes: 'Adelanto',
      },
    ],
  };

  const mockImpact: LifecycleImpactDto = {
    entityType: 'STAFF_MEMBER',
    entityId: 'staff-1',
    entityName: 'Valeria Rojas',
    action: 'DELETE',
    canProceed: true,
    hasLinkedInventory: false,
    strictDependents: [],
    compatibleDependents: [],
    blockers: [],
    warnings: [],
    availableResolutions: [],
  };

  const staffServiceMock = {
    listStaff: vi.fn(),
    createStaffMember: vi.fn(),
    updateStaffMember: vi.fn(),
    updateStatus: vi.fn(),
    getLifecycleImpact: vi.fn(),
    archiveStaffMember: vi.fn(),
  };

  const attributionMock = {
    getRule: vi.fn(),
    saveRule: vi.fn(),
  };

  const schedulingServiceMock = {
    listDisciplines: vi.fn(),
    getCalendar: vi.fn(),
  };

  const compensationServiceMock = {
    listCatalogPolicies: vi.fn(),
    createCatalogPolicy: vi.fn(),
    updateCatalogPolicy: vi.fn(),
    updateCatalogPolicyStatus: vi.fn(),
    deleteCatalogPolicy: vi.fn(),
    listAssignments: vi.fn(),
    assignPolicy: vi.fn(),
    endAssignment: vi.fn(),
    evaluateStaff: vi.fn(),
    listSettlements: vi.fn(),
    getSettlementBatch: vi.fn(),
    createSettlementBatch: vi.fn(),
    updateSettlementDraft: vi.fn(),
    approveSettlement: vi.fn(),
    paySettlement: vi.fn(),
    voidSettlement: vi.fn(),
  };

  const userServiceMock = {
    getUsers: vi.fn(),
  };

  const branchContextMock = {
    activeBranchId: signal<string | null>('branch-1'),
    activeBranch: signal({ id: 'branch-1', name: 'Sede Central' }),
    branches: signal([{ id: 'branch-1', name: 'Sede Central' }]),
  };

  const authServiceMock = {
    currentUser: signal({ id: 'u-1', role: 'ADMIN_TENANT', permissions: ['*'] }),
    hasPermission: vi.fn().mockReturnValue(true),
  };

  const notificationMock = {
    success: vi.fn(),
    error: vi.fn(),
    warning: vi.fn(),
    info: vi.fn(),
    show: vi.fn(),
  };

  beforeEach(async () => {
    vi.clearAllMocks();
    staffServiceMock.listStaff.mockReturnValue(of([mockStaff]));
    staffServiceMock.createStaffMember.mockReturnValue(of({ ...mockStaff, id: 'staff-2', fullName: 'Mateo Silva' }));
    staffServiceMock.updateStaffMember.mockReturnValue(of(mockStaff));
    staffServiceMock.updateStatus.mockReturnValue(of(mockStaff));
    staffServiceMock.getLifecycleImpact.mockReturnValue(of(mockImpact));
    staffServiceMock.archiveStaffMember.mockReturnValue(of(void 0));
    schedulingServiceMock.listDisciplines.mockReturnValue(of([mockDiscipline]));
    schedulingServiceMock.getCalendar.mockReturnValue(of([mockCalendarShift]));
    compensationServiceMock.listCatalogPolicies.mockReturnValue(of([mockCatalogPolicy]));
    compensationServiceMock.createCatalogPolicy.mockReturnValue(of(mockCatalogPolicy));
    compensationServiceMock.updateCatalogPolicy.mockReturnValue(of(mockCatalogPolicy));
    compensationServiceMock.updateCatalogPolicyStatus.mockReturnValue(of(mockCatalogPolicy));
    compensationServiceMock.deleteCatalogPolicy.mockReturnValue(of(void 0));
    compensationServiceMock.listAssignments.mockReturnValue(of([mockAssignment]));
    compensationServiceMock.assignPolicy.mockReturnValue(of(mockAssignment));
    compensationServiceMock.endAssignment.mockReturnValue(of(void 0));
    compensationServiceMock.evaluateStaff.mockReturnValue(of(mockEvaluation));
    compensationServiceMock.listSettlements.mockReturnValue(of([mockBatch]));
    compensationServiceMock.getSettlementBatch.mockReturnValue(of(mockBatch));
    compensationServiceMock.createSettlementBatch.mockReturnValue(of(mockBatch));
    compensationServiceMock.updateSettlementDraft.mockReturnValue(of(mockBatch));
    compensationServiceMock.approveSettlement.mockReturnValue(of(mockBatch));
    compensationServiceMock.paySettlement.mockReturnValue(of({ ...mockBatch, status: 'PAID', statusLabel: 'Pagado' }));
    compensationServiceMock.voidSettlement.mockReturnValue(of({ ...mockBatch, status: 'VOIDED', statusLabel: 'Anulado' }));
    userServiceMock.getUsers.mockReturnValue(of([]));
    authServiceMock.hasPermission.mockReturnValue(true);
    attributionMock.getRule.mockReturnValue(
      of({ chain: ['PRIORITY_CASCADE'], ordering: 'PLAN_PRIORITY_FIRST', preMinutes: 15, postMinutes: 15, allowCashier: false })
    );
    attributionMock.saveRule.mockImplementation((_branch: string, rule: unknown) => of(rule));

    await TestBed.configureTestingModule({
      imports: [StaffComponent],
      providers: [
        provideRouter([]),
        { provide: StaffService, useValue: staffServiceMock },
        { provide: SchedulingService, useValue: schedulingServiceMock },
        { provide: CompensationService, useValue: compensationServiceMock },
        { provide: AttributionService, useValue: attributionMock },
        { provide: UserService, useValue: userServiceMock },
        { provide: BranchContextService, useValue: branchContextMock },
        { provide: AuthService, useValue: authServiceMock },
        { provide: NotificationService, useValue: notificationMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(StaffComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('muestra política asignada en Colaboradores, permite asignar política al guardar y archivar vía modal crítico', () => {
    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Valeria Rojas');
    expect(text).toContain('Coach 40% Sesiones Efectivas');

    component.openCreateStaffDrawer();
    component.formFullName.set('Mateo Silva');
    component.formCategory.set('COACH');
    component.formEngagementType.set('INTERNAL');
    component.formGeneralPolicyId.set('pol-1');
    component.saveStaffMember();

    expect(staffServiceMock.createStaffMember).toHaveBeenCalled();
    expect(compensationServiceMock.assignPolicy).toHaveBeenCalledWith(
      expect.objectContaining({
        staffMemberId: 'staff-2',
        policyId: 'pol-1',
        disciplineId: null,
      })
    );

    component.openArchiveStaffModal(mockStaff);
    component.confirmArchiveStaff();
    expect(staffServiceMock.archiveStaffMember).toHaveBeenCalledWith('staff-1');
  });

  it('administra catálogo reutilizable en pestaña Políticas de Pago con paginación y parámetros SUBSCRIPTION_SESSION_SHARE', () => {
    component.setTab('policies');
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Coach 40% Sesiones Efectivas');
    expect(fixture.nativeElement.querySelector('[data-testid="policies-pagination"]')).toBeTruthy();

    component.openCreateCatalogPolicyDrawer();
    component.catalogPolicyName.set('Coach 50% Días Hábiles');
    component.catalogPolicyMode.set('SUBSCRIPTION_SESSION_SHARE');
    component.catalogPolicyRate.set(50);
    component.catalogPolicyBasis.set('ASSIGNED_CAPACITY');
    component.catalogPolicyWorkingDays.set(26);
    component.saveCatalogPolicy();

    expect(compensationServiceMock.createCatalogPolicy).toHaveBeenCalledWith(
      expect.objectContaining({
        name: 'Coach 50% Días Hábiles',
        compensationMode: 'SUBSCRIPTION_SESSION_SHARE',
        rateAmount: 50,
        config: {
          sessionValuationBasis: 'ASSIGNED_CAPACITY',
          workingDaysDivisor: 26,
          multiAccessCapMode: 'DAILY_BUDGET_SPLIT',
        },
      })
    );
  });

  it('muestra y cambia la regla de ingresos de la sucursal desde Políticas de Pago (TASK-1125)', () => {
    component.setTab('policies');
    fixture.detectChanges();
    const el = (testId: string) => fixture.nativeElement.querySelector(`[data-testid="${testId}"]`) as HTMLElement;
    expect(el('attribution-rule-card').textContent).toContain('Prioridad automática');

    el('change-attribution-rule-btn').click();
    fixture.detectChanges();
    el('rule-preset-manual').click();
    fixture.detectChanges();
    el('save-attribution-rule-btn').click();
    fixture.detectChanges();

    expect(attributionMock.saveRule).toHaveBeenCalledWith('branch-1', expect.objectContaining({ chain: ['OPERATOR_OVERRIDE'] }));
    expect(el('attribution-rule-card').textContent).toContain('Solo asignación manual del operador');
  });

  it('muestra paginación en Coberturas y Excepciones', () => {
    component.setTab('coverage');
    fixture.detectChanges();

    expect(schedulingServiceMock.getCalendar).toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('[data-testid="coverage-pagination"]')).toBeTruthy();
    expect(fixture.nativeElement.textContent).toContain('Suplencia');
    expect(fixture.nativeElement.textContent).toContain('Solapamiento: colaborador');
  });

  it('muestra Hero Banner, evidencia agrupada por plan/cortesía, liquidación con bonos/descuentos y visor histórico en Evaluación y Pagos', () => {
    component.setTab('compensation');
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(fixture.nativeElement.querySelector('[data-testid="eval-staff-hero"]')).toBeTruthy();
    expect(text).toContain('Valeria Rojas');
    expect(text).toContain('Coach 40% Sesiones Efectivas');
    expect(text).toContain('Mensualidad Libre');
    expect(text).toContain('Prueba Gratuita');
    expect(text).toContain('Cortesía');
    expect(text).toContain('1–1 de 1 cortes');
    expect(fixture.nativeElement.querySelector('[data-testid="settlements-pagination"]')).toBeTruthy();

    component.evidenceViewMode.set('byPlan');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Prueba Gratuita');

    component.openCreateSettlementDrawer();
    component.addManualLine('MANUAL_BONUS', 'Bono puntualidad', 50);
    component.addManualLine('MANUAL_DEDUCTION', 'Adelanto', 20);
    expect(component.manualLinesNetTotal()).toBe(30);
    component.saveSettlementBatch(false);

    expect(compensationServiceMock.createSettlementBatch).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        markAsPaid: false,
        manualLines: [
          { itemType: 'MANUAL_BONUS', concept: 'Bono puntualidad', amount: 50 },
          { itemType: 'MANUAL_DEDUCTION', concept: 'Adelanto', amount: 20 },
        ],
      })
    );

    component.openEvidenceDrawer(mockBatch);
    fixture.detectChanges();
    expect(component.evidenceDrawerOpen()).toBe(true);
    expect(compensationServiceMock.getSettlementBatch).toHaveBeenCalledWith('batch-1');

    component.openCriticalBatchModal(mockBatch, 'PAY');
    component.confirmCriticalBatchAction();
    expect(compensationServiceMock.paySettlement).toHaveBeenCalledWith('batch-1');
  });

  describe('filtro de disciplinas en Evaluación y Pagos (BUG-1105)', () => {
    const discipline = (id: string, name: string): DisciplineDto => ({ ...mockDiscipline, id, name });
    const options = () =>
      Array.from(fixture.nativeElement.querySelectorAll('#eval-disc option')).map((o) =>
        (o as HTMLOptionElement).textContent?.trim()
      );

    beforeEach(() => {
      component.disciplines.set([
        discipline('disc-1', 'Musculación'),
        discipline('disc-2', 'Spinning'),
        discipline('disc-3', 'Yoga'),
      ]);
      compensationServiceMock.evaluateStaff.mockReturnValue(
        of({ ...mockEvaluation, activeAssignments: [{ ...mockAssignment, disciplineId: 'disc-2' }] })
      );
    });

    it('ofrece solo las disciplinas de sus turnos del período y de sus políticas', () => {
      component.setTab('compensation');
      fixture.detectChanges();

      expect(options()).toEqual(['Todas las disciplinas', 'Musculación', 'Spinning']);
      expect(schedulingServiceMock.getCalendar).toHaveBeenLastCalledWith({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        from: component.evalFrom(),
        to: component.evalTo(),
      });
    });

    it('conserva las opciones al elegir una y las renueva al cambiar el período', () => {
      component.setTab('compensation');
      fixture.detectChanges();
      component.evalDisciplineId.set('disc-1');
      component.runEvaluation();
      fixture.detectChanges();
      expect(options()).toEqual(['Todas las disciplinas', 'Musculación', 'Spinning']);

      schedulingServiceMock.getCalendar.mockReturnValue(of([{ ...mockCalendarShift, disciplineId: 'disc-3' }]));
      component.evalDisciplineId.set('');
      component.evalFrom.set('2026-11-01');
      fixture.detectChanges();
      expect(options()).toEqual(['Todas las disciplinas', 'Spinning', 'Yoga']);
    });

    it('ofrece todas si no se pudieron consultar sus turnos', () => {
      schedulingServiceMock.getCalendar.mockReturnValue(throwError(() => new Error('sin red')));
      component.setTab('compensation');
      fixture.detectChanges();
      expect(options()).toEqual(['Todas las disciplinas', 'Musculación', 'Spinning', 'Yoga']);
    });
  });
});
