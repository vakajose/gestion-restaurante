import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { SchedulingComponent } from './scheduling.component';
import { SchedulingService } from '../../core/services/scheduling.service';
import { StaffService } from '../../core/services/staff.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import {
  CalendarShiftDto,
  DisciplineDto,
  ScheduleSpaceDto,
  ShiftTemplateDto,
} from '../../core/models/scheduling.models';
import { StaffMemberDto } from '../../core/models/staff.models';
import { LifecycleImpactDto } from '../../core/models/lifecycle.models';

function currentWeekMondayIso(): string {
  const now = new Date();
  const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const day = monday.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  monday.setDate(monday.getDate() + diff);
  const y = monday.getFullYear();
  const m = String(monday.getMonth() + 1).padStart(2, '0');
  const d = String(monday.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

describe('SchedulingComponent (TASK-1060)', () => {
  const currentMondayIso = currentWeekMondayIso();
  let fixture: ComponentFixture<SchedulingComponent>;
  let component: SchedulingComponent;

  const mockDiscipline: DisciplineDto = {
    id: 'disc-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    branchName: 'Sede Central',
    name: 'Musculación Abierta',
    code: 'MUSC',
    colorHex: '#2563EB',
    icon: 'fitness',
    disciplineMode: 'OPEN_AREA',
    disciplineModeLabel: 'Área abierta',
    isDefaultOpen: true,
    status: 'ACTIVE',
    statusLabel: 'Activo',
  };

  const mockSpace: ScheduleSpaceDto = {
    id: 'space-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    branchName: 'Sede Central',
    name: 'Salón Principal',
    capacity: 30,
    status: 'ACTIVE',
    statusLabel: 'Activo',
  };

  const mockStaff: StaffMemberDto = {
    id: 'staff-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    branchName: 'Sede Central',
    fullName: 'Valeria Rojas',
    staffCategory: 'COACH',
    staffCategoryLabel: 'Instructor / Coach',
    engagementType: 'INTERNAL',
    engagementTypeLabel: 'Personal interno',
    status: 'ACTIVE',
    statusLabel: 'Activo',
  };

  const mockTemplate: ShiftTemplateDto = {
    id: 'tpl-1',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    branchName: 'Sede Central',
    disciplineId: 'disc-1',
    disciplineName: 'Musculación Abierta',
    disciplineColor: '#2563EB',
    disciplineMode: 'OPEN_AREA',
    isDefaultOpen: true,
    spaceId: 'space-1',
    spaceName: 'Salón Principal',
    defaultStaffId: 'staff-1',
    defaultStaffName: 'Valeria Rojas',
    title: 'Turno Mañana',
    daysOfWeekMask: 21,
    dayLabels: ['Lun', 'Mié', 'Vie'],
    startTime: '06:00:00',
    endTime: '10:00:00',
    effectiveFrom: '2026-12-01',
    active: true,
  };

  const mockShift: CalendarShiftDto = {
    shiftKey: `tpl:tpl-1:${currentMondayIso}`,
    templateId: 'tpl-1',
    occurrenceId: 'occ-1',
    branchId: 'branch-1',
    title: 'Turno Mañana',
    shiftDate: currentMondayIso,
    startTime: '06:00:00',
    endTime: '10:00:00',
    disciplineId: 'disc-1',
    disciplineName: 'Musculación Abierta',
    disciplineColor: '#2563EB',
    disciplineMode: 'OPEN_AREA',
    isDefaultOpen: true,
    spaceId: 'space-1',
    spaceName: 'Salón Principal',
    assignedStaffId: 'staff-1',
    assignedStaffName: 'Valeria Rojas',
    originalStaffId: 'staff-1',
    originalStaffName: 'Valeria Rojas',
    coverageStatus: 'COVERED',
    coverageStatusLabel: 'Cubierto',
    hasOverlap: true,
    overlappingCount: 2,
    overlapReasons: ['COACH_CONFLICT'],
    adHoc: false,
    notes: 'Cobertura normal',
  };

  const mockImpact: LifecycleImpactDto = {
    entityType: 'SHIFT_TEMPLATE',
    entityId: 'tpl-1',
    entityName: 'Turno Mañana',
    action: 'DELETE',
    canProceed: true,
    hasLinkedInventory: false,
    strictDependents: [],
    compatibleDependents: [],
    blockers: [],
    warnings: [],
    availableResolutions: [],
  };

  const schedulingServiceMock = {
    listDisciplines: vi.fn(),
    createDiscipline: vi.fn(),
    updateDiscipline: vi.fn(),
    updateDisciplineStatus: vi.fn(),
    getDisciplineLifecycleImpact: vi.fn(),
    archiveDiscipline: vi.fn(),
    listSpaces: vi.fn(),
    createSpace: vi.fn(),
    updateSpace: vi.fn(),
    updateSpaceStatus: vi.fn(),
    getSpaceLifecycleImpact: vi.fn(),
    archiveSpace: vi.fn(),
    listTemplates: vi.fn(),
    createTemplate: vi.fn(),
    updateTemplate: vi.fn(),
    updateTemplateStatus: vi.fn(),
    getTemplateLifecycleImpact: vi.fn(),
    archiveTemplate: vi.fn(),
    getCalendar: vi.fn(),
    upsertOccurrence: vi.fn(),
    deleteOccurrence: vi.fn(),
  };

  const staffServiceMock = {
    listStaff: vi.fn(),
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
    schedulingServiceMock.listDisciplines.mockReturnValue(of([mockDiscipline]));
    schedulingServiceMock.listSpaces.mockReturnValue(of([mockSpace]));
    schedulingServiceMock.listTemplates.mockReturnValue(of([mockTemplate]));
    schedulingServiceMock.getCalendar.mockReturnValue(of([mockShift]));
    schedulingServiceMock.upsertOccurrence.mockReturnValue(of(mockShift));
    schedulingServiceMock.deleteOccurrence.mockReturnValue(of(void 0));
    schedulingServiceMock.createTemplate.mockReturnValue(of(mockTemplate));
    schedulingServiceMock.getTemplateLifecycleImpact.mockReturnValue(of(mockImpact));
    schedulingServiceMock.archiveTemplate.mockReturnValue(of(void 0));
    schedulingServiceMock.createDiscipline.mockReturnValue(of(mockDiscipline));
    schedulingServiceMock.getDisciplineLifecycleImpact.mockReturnValue(
      of({ ...mockImpact, entityType: 'DISCIPLINE', entityId: 'disc-1', entityName: 'Musculación Abierta' })
    );
    schedulingServiceMock.archiveDiscipline.mockReturnValue(of(void 0));
    schedulingServiceMock.createSpace.mockReturnValue(of(mockSpace));
    schedulingServiceMock.getSpaceLifecycleImpact.mockReturnValue(
      of({ ...mockImpact, entityType: 'SCHEDULE_SPACE', entityId: 'space-1', entityName: 'Salón Principal' })
    );
    schedulingServiceMock.archiveSpace.mockReturnValue(of(void 0));
    staffServiceMock.listStaff.mockReturnValue(of([mockStaff]));
    authServiceMock.hasPermission.mockReturnValue(true);

    await TestBed.configureTestingModule({
      imports: [SchedulingComponent],
      providers: [
        provideRouter([]),
        { provide: SchedulingService, useValue: schedulingServiceMock },
        { provide: StaffService, useValue: staffServiceMock },
        { provide: BranchContextService, useValue: branchContextMock },
        { provide: AuthService, useValue: authServiceMock },
        { provide: NotificationService, useValue: notificationMock },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(SchedulingComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renderiza calendario semanal, conmuta a vista cronológica y reconsulta con filtros', () => {
    expect(schedulingServiceMock.getCalendar).toHaveBeenCalledTimes(1);
    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Horarios y Turnos');
    expect(text).toContain('Musculación Abierta');
    expect(text).toContain('Cubierto');
    expect(text).toContain('Comparte colaborador');

    component.setCalendarViewMode('list');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="calendar-list-table"]')).toBeTruthy();

    component.filterDisciplineId.set('disc-1');
    component.loadCalendar();
    expect(schedulingServiceMock.getCalendar).toHaveBeenLastCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        disciplineId: 'disc-1',
      })
    );
  });

  it('abre drawer de ocurrencia para registrar suplencia o revertir excepción', () => {
    component.openOccurrenceDrawer(mockShift);
    fixture.detectChanges();
    expect(component.occurrenceDrawerOpen()).toBe(true);

    component.occurrenceStatus.set('SUBSTITUTED');
    component.occurrenceStaffId.set('staff-1');
    component.occurrenceNotes.set('Suplencia autorizada');
    component.saveOccurrence();

    expect(schedulingServiceMock.upsertOccurrence).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        templateId: 'tpl-1',
        shiftDate: currentMondayIso,
        coverageStatus: 'SUBSTITUTED',
        notes: 'Suplencia autorizada',
      })
    );

    component.openOccurrenceDrawer(mockShift);
    component.revertOccurrenceException();
    expect(schedulingServiceMock.deleteOccurrence).toHaveBeenCalledWith('occ-1');
  });

  it('cambia a pestaña de plantillas, crea plantilla por drawer y archiva vía modal de impacto', () => {
    component.setTab('templates');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Turno Mañana');

    component.openCreateTemplateDrawer();
    component.templateTitle.set('Spinning Tarde');
    component.templateDisciplineId.set('disc-1');
    component.templateDaysMask.set(10);
    component.templateStartTime.set('18:00');
    component.templateEndTime.set('19:00');
    component.templateEffectiveFrom.set('2026-12-15');
    component.saveTemplate();

    expect(schedulingServiceMock.createTemplate).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        disciplineId: 'disc-1',
        title: 'Spinning Tarde',
        daysOfWeekMask: 10,
      })
    );

    component.openArchiveModal('TEMPLATE', mockTemplate.id);
    expect(schedulingServiceMock.getTemplateLifecycleImpact).toHaveBeenCalledWith('tpl-1', 'DELETE');
    component.confirmLifecycleExecution();
    expect(schedulingServiceMock.archiveTemplate).toHaveBeenCalledWith('tpl-1');
  });

  it('gestiona disciplinas y salones en pestaña catalog con etiquetas en español', () => {
    component.setTab('catalog');
    fixture.detectChanges();
    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Área abierta');
    expect(text).toContain('Por defecto abierta');
    expect(text).toContain('Salón Principal');

    component.openCreateDisciplineDrawer();
    component.disciplineName.set('CrossFit');
    component.disciplineMode.set('DIRECTED_CLASS');
    component.saveDiscipline();
    expect(schedulingServiceMock.createDiscipline).toHaveBeenCalledWith(
      expect.objectContaining({
        name: 'CrossFit',
        disciplineMode: 'DIRECTED_CLASS',
      })
    );

    component.openCreateSpaceDrawer();
    component.spaceName.set('Box Norte');
    component.spaceCapacity.set(20);
    component.saveSpace();
    expect(schedulingServiceMock.createSpace).toHaveBeenCalledWith(
      expect.objectContaining({
        branchId: 'branch-1',
        name: 'Box Norte',
        capacity: 20,
      })
    );
  });

  it('explica qué comparten los turnos cruzados al abrir la cobertura (BUG-1109)', () => {
    component.openOccurrenceDrawer({ ...mockShift, overlapReasons: ['COACH_CONFLICT', 'SPACE_CONFLICT'] });
    fixture.detectChanges();
    const notice = () => fixture.nativeElement.querySelector('[data-testid="overlap-notice"]') as HTMLElement | null;
    expect(notice()?.textContent).toContain('Comparte colaborador y salón');

    component.openOccurrenceDrawer({ ...mockShift, hasOverlap: false, overlapReasons: [] });
    fixture.detectChanges();
    expect(notice()).toBeNull();
  });
});
