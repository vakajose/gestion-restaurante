import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { of } from 'rxjs';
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
  StaffCompensationPolicyDto,
  StaffEvaluationSnapshotDto,
  StaffSettlementBatchDto,
} from '../../core/models/compensation.models';
import { LifecycleImpactDto } from '../../core/models/lifecycle.models';

describe('StaffComponent (TASK-1061)', () => {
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
    adHoc: false,
  };

  const mockPolicy: StaffCompensationPolicyDto = {
    id: 'pol-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    staffMemberId: 'staff-1',
    staffMemberName: 'Valeria Rojas',
    compensationMode: 'PER_ATTENDEE',
    compensationModeLabel: 'Por asistente válido',
    rateAmount: 10,
    effectiveFrom: '2026-12-01',
    active: true,
  };

  const mockEvaluation: StaffEvaluationSnapshotDto = {
    branchId: 'branch-1',
    staffMemberId: 'staff-1',
    staffMemberName: 'Valeria Rojas',
    fromDate: '2026-12-01',
    toDate: '2026-12-15',
    dedupWindowMinutes: 60,
    attendanceEnforcementMode: 'OPEN_BY_SCHEDULE',
    attendanceEnforcementLabel: 'Asistencia abierta según horario programado',
    shiftsCoveredCount: 3,
    hoursWorked: 12,
    validAttendancesCount: 24,
    uniqueCustomersCount: 18,
    rawCheckInsCount: 29,
    hadOverlaps: true,
    appliedMode: 'PER_ATTENDEE',
    appliedModeLabel: 'Por asistente válido',
    suggestedAmount: 240,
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
        validAttendances: 24,
        uniqueCustomers: 18,
        rawCheckIns: 29,
        overlapWarning: true,
        overlapNote: 'Coincide con otra disciplina en este horario',
        suggestedAmount: 240,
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
    validAttendancesCount: 24,
    uniqueCustomersCount: 18,
    hadOverlaps: true,
    dedupWindowMinutes: 60,
    calculatedAmount: 240,
    manualAdjustment: 10,
    finalAmount: 250,
    status: 'APPROVED',
    statusLabel: 'Aprobado',
    items: [],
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

  const schedulingServiceMock = {
    listDisciplines: vi.fn(),
    getCalendar: vi.fn(),
  };

  const compensationServiceMock = {
    listPolicies: vi.fn(),
    upsertPolicy: vi.fn(),
    evaluateStaff: vi.fn(),
    listSettlements: vi.fn(),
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
    staffServiceMock.createStaffMember.mockReturnValue(of(mockStaff));
    staffServiceMock.updateStaffMember.mockReturnValue(of(mockStaff));
    staffServiceMock.updateStatus.mockReturnValue(of(mockStaff));
    staffServiceMock.getLifecycleImpact.mockReturnValue(of(mockImpact));
    staffServiceMock.archiveStaffMember.mockReturnValue(of(void 0));
    schedulingServiceMock.listDisciplines.mockReturnValue(of([mockDiscipline]));
    schedulingServiceMock.getCalendar.mockReturnValue(of([mockCalendarShift]));
    compensationServiceMock.listPolicies.mockReturnValue(of([mockPolicy]));
    compensationServiceMock.upsertPolicy.mockReturnValue(of(mockPolicy));
    compensationServiceMock.evaluateStaff.mockReturnValue(of(mockEvaluation));
    compensationServiceMock.listSettlements.mockReturnValue(of([mockBatch]));
    compensationServiceMock.createSettlementBatch.mockReturnValue(of({ ...mockBatch, status: 'DRAFT', statusLabel: 'Borrador' }));
    compensationServiceMock.updateSettlementDraft.mockReturnValue(of({ ...mockBatch, status: 'DRAFT', statusLabel: 'Borrador' }));
    compensationServiceMock.approveSettlement.mockReturnValue(of(mockBatch));
    compensationServiceMock.paySettlement.mockReturnValue(of({ ...mockBatch, status: 'PAID', statusLabel: 'Pagado' }));
    compensationServiceMock.voidSettlement.mockReturnValue(of({ ...mockBatch, status: 'VOIDED', statusLabel: 'Anulado' }));
    userServiceMock.getUsers.mockReturnValue(
      of([
        {
          id: 'user-1',
          tenantId: 'tenant-1',
          username: 'vrojas',
          fullName: 'Valeria Rojas',
          role: 'COACH',
          isActive: true,
          createdAt: '2026-12-01T00:00:00Z',
        },
      ])
    );
    authServiceMock.hasPermission.mockReturnValue(true);

    await TestBed.configureTestingModule({
      imports: [StaffComponent],
      providers: [
        provideRouter([]),
        { provide: StaffService, useValue: staffServiceMock },
        { provide: SchedulingService, useValue: schedulingServiceMock },
        { provide: CompensationService, useValue: compensationServiceMock },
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

  it('muestra directorio de colaboradores en pestaña inicial, crea colaborador por drawer y archiva vía modal crítico', () => {
    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Valeria Rojas');
    expect(text).toContain('Instructor / Coach');
    expect(text).toContain('Personal interno');

    component.openCreateStaffDrawer();
    component.formFullName.set('Mateo Silva');
    component.formCategory.set('RECEPTIONIST');
    component.formEngagementType.set('INTERNAL');
    component.saveStaffMember();

    expect(staffServiceMock.createStaffMember).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        fullName: 'Mateo Silva',
        staffCategory: 'RECEPTIONIST',
        engagementType: 'INTERNAL',
      })
    );

    component.openArchiveStaffModal(mockStaff);
    expect(staffServiceMock.getLifecycleImpact).toHaveBeenCalledWith('staff-1', 'DELETE');
    component.confirmArchiveStaff();
    expect(staffServiceMock.archiveStaffMember).toHaveBeenCalledWith('staff-1');
  });

  it('consulta coberturas y excepciones en SchedulingService al abrir pestaña coverage', () => {
    component.setTab('coverage');
    fixture.detectChanges();

    expect(schedulingServiceMock.getCalendar).toHaveBeenCalled();
    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Turno Mañana');
    expect(text).toContain('Suplencia');
    expect(text).toContain('Solapamiento');
  });

  it('evalúa asistencias y liquidaciones en pestaña compensation con drawers y modal crítico de pago/anulación', () => {
    component.setTab('compensation');
    component.selectedEvalStaffId.set('staff-1');
    component.runEvaluation();
    fixture.detectChanges();

    expect(compensationServiceMock.evaluateStaff).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
      })
    );
    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Por asistente válido');
    expect(text).toContain('24');
    expect(text).toContain('29');
    expect(text).toContain('240.00');

    component.openPolicyDrawer();
    component.policyMode.set('HOURLY');
    component.policyRateAmount.set(40);
    component.savePolicy();
    expect(compensationServiceMock.upsertPolicy).toHaveBeenCalledWith(
      expect.objectContaining({
        staffMemberId: 'staff-1',
        compensationMode: 'HOURLY',
        rateAmount: 40,
      })
    );

    component.openCreateSettlementDrawer();
    component.settlementAdjustment.set(25);
    component.settlementNotes.set('Bono de desempeño');
    component.saveSettlementBatch();
    expect(compensationServiceMock.createSettlementBatch).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        staffMemberId: 'staff-1',
        manualAdjustment: 25,
      })
    );

    component.openCriticalBatchModal(mockBatch, 'PAY');
    fixture.detectChanges();
    expect(component.criticalModalOpen()).toBe(true);
    component.confirmCriticalBatchAction();
    expect(compensationServiceMock.paySettlement).toHaveBeenCalledWith('batch-1');

    component.openCriticalBatchModal(mockBatch, 'VOID');
    component.confirmCriticalBatchAction();
    expect(compensationServiceMock.voidSettlement).toHaveBeenCalledWith('batch-1');
  });
});
