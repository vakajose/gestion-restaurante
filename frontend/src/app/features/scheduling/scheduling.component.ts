import { CommonModule } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import {
  COVERAGE_STATUS_OPTIONS,
  CalendarShiftDto,
  DISCIPLINE_MODE_OPTIONS,
  DisciplineDto,
  DisciplineMode,
  ScheduleSpaceDto,
  ShiftCoverageStatus,
  ShiftTemplateDto,
  WEEKDAY_BITS,
  overlapReasonLabel,
} from '../../core/models/scheduling.models';
import { StaffMemberDto } from '../../core/models/staff.models';
import { LifecycleImpactDto } from '../../core/models/lifecycle.models';
import { SchedulingService } from '../../core/services/scheduling.service';
import { StaffService } from '../../core/services/staff.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  LifecycleImpactModalComponent,
  ModuleContextChipsComponent,
  ModuleContextTab,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  StepSectionComponent,
  TablePaginationComponent,
  UiBadgeColor,
} from '../../shared/components/ui';

export type SchedulingTab = 'calendar' | 'templates' | 'catalog';
export type CalendarViewMode = 'week' | 'list';
export type SchedulingArchiveKind = 'TEMPLATE' | 'DISCIPLINE' | 'SPACE';

interface WeekColumn {
  isoDate: string;
  dayShort: string;
  displayDate: string;
}

const DISCIPLINE_COLOR_PRESETS = ['#2563EB', '#059669', '#D97706', '#DC2626', '#7C3AED', '#0891B2'];

function parseIsoDateLocal(isoDate: string): Date {
  const [y, m, d] = isoDate.split('-').map((n) => Number(n));
  return new Date(y, (m || 1) - 1, d || 1);
}

function toIsoDateLocal(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function startOfWeekMonday(date: Date): Date {
  const copy = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const day = copy.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  copy.setDate(copy.getDate() + diff);
  return copy;
}

function addDaysLocal(isoDate: string, days: number): string {
  const dt = parseIsoDateLocal(isoDate);
  dt.setDate(dt.getDate() + days);
  return toIsoDateLocal(dt);
}

export function formatUiDate(isoDate?: string | null): string {
  if (!isoDate || isoDate.length < 10) return '—';
  const [y, m, d] = isoDate.slice(0, 10).split('-');
  return `${d}/${m}/${y}`;
}

@Component({
  selector: 'app-scheduling',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    PageWrapperComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    SearchableSelectComponent,
    StepSectionComponent,
    TablePaginationComponent,
    LifecycleImpactModalComponent,
    ModuleContextChipsComponent,
  ],
  templateUrl: './scheduling.component.html',
})
export class SchedulingComponent implements OnInit {
  private readonly schedulingService = inject(SchedulingService);
  private readonly staffService = inject(StaffService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly authService = inject(AuthService, { optional: true });
  private readonly notificationService = inject(NotificationService, { optional: true });
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly weekdayBits = WEEKDAY_BITS;
  readonly disciplineModeOptions = DISCIPLINE_MODE_OPTIONS;
  readonly coverageStatusOptions = COVERAGE_STATUS_OPTIONS;
  readonly colorPresets = DISCIPLINE_COLOR_PRESETS;

  readonly canWrite = computed<boolean>(() => this.authService?.hasPermission?.('scheduling:write') ?? true);
  readonly canDelete = computed<boolean>(() => this.authService?.hasPermission?.('scheduling:delete') ?? true);

  readonly activeTab = signal<SchedulingTab>('calendar');
  readonly overlapReasonLabel = overlapReasonLabel;
  readonly contextTabs: ModuleContextTab[] = [
    { key: 'calendar', label: 'Calendario', icon: 'calendar', testId: 'scheduling-tab-calendar' },
    { key: 'templates', label: 'Plantillas de Turnos', icon: 'clock', testId: 'scheduling-tab-templates' },
    { key: 'catalog', label: 'Disciplinas y Salones', icon: 'fitness', testId: 'scheduling-tab-catalog' },
  ];

  onContextTabChange(key: string): void {
    this.setTab(key as SchedulingTab);
  }
  readonly calendarViewMode = signal<CalendarViewMode>('week');
  readonly weekStartIso = signal<string>(toIsoDateLocal(startOfWeekMonday(new Date())));

  readonly weekEndIso = computed<string>(() => addDaysLocal(this.weekStartIso(), 6));
  readonly weekRangeLabel = computed<string>(
    () => `${formatUiDate(this.weekStartIso())} — ${formatUiDate(this.weekEndIso())}`
  );

  readonly weekColumns = computed<WeekColumn[]>(() => {
    const labels = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];
    const start = this.weekStartIso();
    return labels.map((dayShort, idx) => {
      const isoDate = addDaysLocal(start, idx);
      return {
        isoDate,
        dayShort,
        displayDate: formatUiDate(isoDate).slice(0, 5),
      };
    });
  });

  // Datos maestros y calendario
  readonly disciplines = signal<DisciplineDto[]>([]);
  readonly spaces = signal<ScheduleSpaceDto[]>([]);
  readonly staffMembers = signal<StaffMemberDto[]>([]);
  readonly templates = signal<ShiftTemplateDto[]>([]);
  readonly calendarShifts = signal<CalendarShiftDto[]>([]);

  readonly isLoadingCalendar = signal<boolean>(false);
  readonly isLoadingTemplates = signal<boolean>(false);
  readonly isLoadingCatalog = signal<boolean>(false);

  // Filtros calendario
  readonly filterDisciplineId = signal<string>('');
  readonly filterStaffId = signal<string>('');
  readonly filterSpaceId = signal<string>('');

  // Filtros y paginación de plantillas
  readonly templateSearch = signal<string>('');
  readonly templatesActiveOnly = signal<boolean>(false);
  readonly templatePage = signal<number>(1);
  readonly templatePageSize = signal<number>(10);

  readonly filteredTemplates = computed<ShiftTemplateDto[]>(() => {
    const query = this.templateSearch().trim().toLowerCase();
    const onlyActive = this.templatesActiveOnly();
    return this.templates().filter((t) => {
      if (onlyActive && !t.active) return false;
      if (!query) return true;
      const haystack = [
        t.title ?? '',
        t.disciplineName,
        t.spaceName ?? '',
        t.defaultStaffName ?? '',
      ]
        .join(' ')
        .toLowerCase();
      return haystack.includes(query);
    });
  });

  readonly pagedTemplates = computed<ShiftTemplateDto[]>(() => {
    const all = this.filteredTemplates();
    const pageSize = Math.max(1, this.templatePageSize());
    const maxPage = Math.max(1, Math.ceil(all.length / pageSize));
    const currentPage = Math.min(this.templatePage(), maxPage);
    const start = (currentPage - 1) * pageSize;
    return all.slice(start, start + pageSize);
  });

  readonly staffOptions = computed<SearchableSelectOption[]>(() =>
    this.staffMembers()
      .filter((s) => s.status === 'ACTIVE')
      .map((s) => ({
        value: s.id,
        label: s.fullName,
        sublabel: s.staffCategoryLabel,
      }))
  );

  // Drawer de ocurrencia / cobertura / turno extraordinario
  readonly occurrenceDrawerOpen = signal<boolean>(false);
  readonly occurrenceDirty = signal<boolean>(false);
  readonly isSavingOccurrence = signal<boolean>(false);
  readonly editingShift = signal<CalendarShiftDto | null>(null);
  readonly occurrenceDate = signal<string>(toIsoDateLocal(new Date()));
  readonly occurrenceStartTime = signal<string>('08:00');
  readonly occurrenceEndTime = signal<string>('10:00');
  readonly occurrenceDisciplineId = signal<string>('');
  readonly occurrenceSpaceId = signal<string>('');
  readonly occurrenceStaffId = signal<string>('');
  readonly occurrenceStatus = signal<ShiftCoverageStatus>('COVERED');
  readonly occurrenceNotes = signal<string>('');

  // Drawer de plantilla
  readonly templateDrawerOpen = signal<boolean>(false);
  readonly templateDirty = signal<boolean>(false);
  readonly isSavingTemplate = signal<boolean>(false);
  readonly templateStep = signal<1 | 2>(1);
  readonly editingTemplateId = signal<string | null>(null);
  readonly templateTitle = signal<string>('');
  readonly templateDisciplineId = signal<string>('');
  readonly templateSpaceId = signal<string>('');
  readonly templateDefaultStaffId = signal<string>('');
  readonly templateDaysMask = signal<number>(31);
  readonly templateStartTime = signal<string>('07:00');
  readonly templateEndTime = signal<string>('11:00');
  readonly templateEffectiveFrom = signal<string>(toIsoDateLocal(new Date()));
  readonly templateEffectiveUntil = signal<string>('');
  readonly templateNotes = signal<string>('');

  // Drawer de disciplina
  readonly disciplineDrawerOpen = signal<boolean>(false);
  readonly disciplineDirty = signal<boolean>(false);
  readonly isSavingDiscipline = signal<boolean>(false);
  readonly editingDisciplineId = signal<string | null>(null);
  readonly disciplineName = signal<string>('');
  readonly disciplineCode = signal<string>('');
  readonly disciplineColorHex = signal<string>('#2563EB');
  readonly disciplineMode = signal<DisciplineMode>('DIRECTED_CLASS');
  readonly disciplineIsDefaultOpen = signal<boolean>(false);
  readonly disciplineNotes = signal<string>('');

  // Drawer de salón
  readonly spaceDrawerOpen = signal<boolean>(false);
  readonly spaceDirty = signal<boolean>(false);
  readonly isSavingSpace = signal<boolean>(false);
  readonly editingSpaceId = signal<string | null>(null);
  readonly spaceName = signal<string>('');
  readonly spaceCapacity = signal<number | null>(null);
  readonly spaceNotes = signal<string>('');

  // Modal crítico de archivado (LifecycleImpactModal)
  readonly archiveModalOpen = signal<boolean>(false);
  readonly isLoadingArchiveImpact = signal<boolean>(false);
  readonly isSubmittingArchive = signal<boolean>(false);
  readonly archiveImpact = signal<LifecycleImpactDto | null>(null);
  readonly pendingArchiveKind = signal<SchedulingArchiveKind | null>(null);
  readonly pendingArchiveId = signal<string | null>(null);

  private lastLoadedBranchId: string | null | undefined = undefined;

  constructor() {
    effect(() => {
      const branchId = this.branchContextService.activeBranchId();
      if (this.lastLoadedBranchId === undefined) return;
      if (branchId !== this.lastLoadedBranchId) {
        this.lastLoadedBranchId = branchId;
        untracked(() => this.reloadAll());
      }
    });
  }

  ngOnInit(): void {
    this.lastLoadedBranchId = this.branchContextService.activeBranchId();
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const tab = params.get('tab');
      if (tab === 'calendar' || tab === 'templates' || tab === 'catalog') {
        this.activeTab.set(tab);
      }
    });
    this.reloadAll();
  }

  setTab(tab: SchedulingTab): void {
    this.activeTab.set(tab);
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab },
      queryParamsHandling: 'merge',
    });
  }

  setCalendarViewMode(mode: CalendarViewMode): void {
    this.calendarViewMode.set(mode);
  }

  previousWeek(): void {
    this.weekStartIso.set(addDaysLocal(this.weekStartIso(), -7));
    this.loadCalendar();
  }

  currentWeek(): void {
    this.weekStartIso.set(toIsoDateLocal(startOfWeekMonday(new Date())));
    this.loadCalendar();
  }

  nextWeek(): void {
    this.weekStartIso.set(addDaysLocal(this.weekStartIso(), 7));
    this.loadCalendar();
  }

  reloadAll(): void {
    this.loadReferenceCatalogs();
    this.loadCalendar();
    this.loadTemplates();
  }

  loadReferenceCatalogs(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.isLoadingCatalog.set(true);
    this.schedulingService.listDisciplines(branchId).subscribe({
      next: (rows) => {
        this.disciplines.set(rows);
        this.isLoadingCatalog.set(false);
      },
      error: () => this.isLoadingCatalog.set(false),
    });
    this.schedulingService.listSpaces(branchId).subscribe({
      next: (rows) => this.spaces.set(rows),
    });
    this.staffService.listStaff({ branchId, status: 'ACTIVE' }).subscribe({
      next: (rows) => this.staffMembers.set(rows),
    });
  }

  loadCalendar(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.isLoadingCalendar.set(true);
    this.schedulingService
      .getCalendar({
        branchId,
        from: this.weekStartIso(),
        to: this.weekEndIso(),
        disciplineId: this.filterDisciplineId() || null,
        staffMemberId: this.filterStaffId() || null,
        spaceId: this.filterSpaceId() || null,
      })
      .subscribe({
        next: (rows) => {
          this.calendarShifts.set(rows);
          this.isLoadingCalendar.set(false);
        },
        error: () => this.isLoadingCalendar.set(false),
      });
  }

  loadTemplates(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.isLoadingTemplates.set(true);
    this.schedulingService.listTemplates(branchId).subscribe({
      next: (rows) => {
        this.templates.set(rows);
        this.isLoadingTemplates.set(false);
      },
      error: () => this.isLoadingTemplates.set(false),
    });
  }

  clearCalendarFilters(): void {
    this.filterDisciplineId.set('');
    this.filterStaffId.set('');
    this.filterSpaceId.set('');
    this.loadCalendar();
  }

  shiftsForDay(isoDate: string): CalendarShiftDto[] {
    return this.calendarShifts()
      .filter((s) => s.shiftDate === isoDate)
      .sort((a, b) => a.startTime.localeCompare(b.startTime));
  }

  chronologicalShifts(): CalendarShiftDto[] {
    return [...this.calendarShifts()].sort((a, b) => {
      const dateCmp = a.shiftDate.localeCompare(b.shiftDate);
      return dateCmp !== 0 ? dateCmp : a.startTime.localeCompare(b.startTime);
    });
  }

  formatDate(isoDate?: string | null): string {
    return formatUiDate(isoDate);
  }

  formatTime(value?: string | null): string {
    return value ? value.slice(0, 5) : '—';
  }

  coverageBadgeColor(status: ShiftCoverageStatus): UiBadgeColor {
    switch (status) {
      case 'COVERED':
        return 'success';
      case 'SUBSTITUTED':
        return 'warning';
      case 'ABSENT':
      case 'CANCELLED':
        return 'error';
      default:
        return 'info';
    }
  }

  // ==================== Ocurrencias y Turno Extraordinario ====================

  openOccurrenceDrawer(shift: CalendarShiftDto): void {
    this.editingShift.set(shift);
    this.occurrenceDate.set(shift.shiftDate);
    this.occurrenceStartTime.set(shift.startTime.slice(0, 5));
    this.occurrenceEndTime.set(shift.endTime.slice(0, 5));
    this.occurrenceDisciplineId.set(shift.disciplineId);
    this.occurrenceSpaceId.set(shift.spaceId ?? '');
    this.occurrenceStaffId.set(shift.assignedStaffId ?? '');
    this.occurrenceStatus.set(shift.coverageStatus === 'SCHEDULED' ? 'COVERED' : shift.coverageStatus);
    this.occurrenceNotes.set(shift.notes ?? '');
    this.occurrenceDirty.set(false);
    this.occurrenceDrawerOpen.set(true);
  }

  openAdHocShiftDrawer(): void {
    const activeDisciplines = this.disciplines().filter((d) => d.status === 'ACTIVE');
    this.editingShift.set(null);
    this.occurrenceDate.set(this.weekStartIso());
    this.occurrenceStartTime.set('08:00');
    this.occurrenceEndTime.set('09:30');
    this.occurrenceDisciplineId.set(activeDisciplines[0]?.id ?? '');
    this.occurrenceSpaceId.set('');
    this.occurrenceStaffId.set('');
    this.occurrenceStatus.set('SCHEDULED');
    this.occurrenceNotes.set('');
    this.occurrenceDirty.set(false);
    this.occurrenceDrawerOpen.set(true);
  }

  saveOccurrence(): void {
    if (this.isSavingOccurrence()) return;
    const shift = this.editingShift();
    const branchId = shift?.branchId || this.branchContextService.activeBranchId();
    if (!shift && !this.occurrenceDisciplineId()) return;

    this.isSavingOccurrence.set(true);
    this.schedulingService
      .upsertOccurrence({
        branchId,
        templateId: shift?.templateId ?? null,
        shiftDate: this.occurrenceDate(),
        startTime: this.occurrenceStartTime(),
        endTime: this.occurrenceEndTime(),
        disciplineId: this.occurrenceDisciplineId() || shift?.disciplineId || null,
        spaceId: this.occurrenceSpaceId() || null,
        assignedStaffId: this.occurrenceStaffId() || null,
        coverageStatus: this.occurrenceStatus(),
        notes: this.occurrenceNotes().trim() || null,
      })
      .subscribe({
        next: () => {
          this.isSavingOccurrence.set(false);
          this.occurrenceDirty.set(false);
          this.occurrenceDrawerOpen.set(false);
          this.notificationService?.success(
            shift ? 'Cobertura del turno actualizada.' : 'Turno extraordinario registrado.'
          );
          this.loadCalendar();
        },
        error: () => this.isSavingOccurrence.set(false),
      });
  }

  revertOccurrenceException(): void {
    const occurrenceId = this.editingShift()?.occurrenceId;
    if (!occurrenceId || this.isSavingOccurrence()) return;
    this.isSavingOccurrence.set(true);
    this.schedulingService.deleteOccurrence(occurrenceId).subscribe({
      next: () => {
        this.isSavingOccurrence.set(false);
        this.occurrenceDirty.set(false);
        this.occurrenceDrawerOpen.set(false);
        this.notificationService?.success('Excepción revertida al horario base de la plantilla.');
        this.loadCalendar();
      },
      error: () => this.isSavingOccurrence.set(false),
    });
  }

  // ==================== Plantillas Recurrentes ====================

  openCreateTemplateDrawer(): void {
    const activeDisciplines = this.disciplines().filter((d) => d.status === 'ACTIVE');
    this.editingTemplateId.set(null);
    this.templateStep.set(1);
    this.templateTitle.set('');
    this.templateDisciplineId.set(activeDisciplines[0]?.id ?? '');
    this.templateSpaceId.set('');
    this.templateDefaultStaffId.set('');
    this.templateDaysMask.set(31);
    this.templateStartTime.set('07:00');
    this.templateEndTime.set('11:00');
    this.templateEffectiveFrom.set(toIsoDateLocal(new Date()));
    this.templateEffectiveUntil.set('');
    this.templateNotes.set('');
    this.templateDirty.set(false);
    this.templateDrawerOpen.set(true);
  }

  openEditTemplateDrawer(tpl: ShiftTemplateDto): void {
    this.editingTemplateId.set(tpl.id);
    this.templateStep.set(1);
    this.templateTitle.set(tpl.title ?? '');
    this.templateDisciplineId.set(tpl.disciplineId);
    this.templateSpaceId.set(tpl.spaceId ?? '');
    this.templateDefaultStaffId.set(tpl.defaultStaffId ?? '');
    this.templateDaysMask.set(tpl.daysOfWeekMask);
    this.templateStartTime.set(tpl.startTime.slice(0, 5));
    this.templateEndTime.set(tpl.endTime.slice(0, 5));
    this.templateEffectiveFrom.set(tpl.effectiveFrom);
    this.templateEffectiveUntil.set(tpl.effectiveUntil ?? '');
    this.templateNotes.set(tpl.notes ?? '');
    this.templateDirty.set(false);
    this.templateDrawerOpen.set(true);
  }

  isWeekdaySelected(bit: number): boolean {
    return (this.templateDaysMask() & bit) === bit;
  }

  toggleWeekdayBit(bit: number): void {
    this.templateDaysMask.update((mask) => mask ^ bit);
    this.templateDirty.set(true);
  }

  saveTemplate(): void {
    const branchId = this.branchContextService.activeBranchId();
    if (!this.templateDisciplineId() || this.templateDaysMask() <= 0 || this.isSavingTemplate()) {
      return;
    }
    const existingId = this.editingTemplateId();
    if (!existingId && !branchId) return;

    this.isSavingTemplate.set(true);
    const basePayload = {
      disciplineId: this.templateDisciplineId(),
      spaceId: this.templateSpaceId() || null,
      defaultStaffId: this.templateDefaultStaffId() || null,
      title: this.templateTitle().trim() || null,
      daysOfWeekMask: this.templateDaysMask(),
      startTime: this.templateStartTime(),
      endTime: this.templateEndTime(),
      effectiveFrom: this.templateEffectiveFrom(),
      effectiveUntil: this.templateEffectiveUntil() || null,
      notes: this.templateNotes().trim() || null,
    };

    const req$ = existingId
      ? this.schedulingService.updateTemplate(existingId, basePayload)
      : this.schedulingService.createTemplate({ branchId: branchId!, ...basePayload });

    req$.subscribe({
      next: () => {
        this.isSavingTemplate.set(false);
        this.templateDirty.set(false);
        this.templateDrawerOpen.set(false);
        this.notificationService?.success(
          existingId ? 'Plantilla de turno actualizada.' : 'Plantilla de turno creada.'
        );
        this.loadTemplates();
        this.loadCalendar();
      },
      error: () => this.isSavingTemplate.set(false),
    });
  }

  toggleTemplateStatus(tpl: ShiftTemplateDto): void {
    this.schedulingService.updateTemplateStatus(tpl.id, !tpl.active).subscribe({
      next: () => {
        this.notificationService?.success(!tpl.active ? 'Plantilla activada.' : 'Plantilla pausada.');
        this.loadTemplates();
        this.loadCalendar();
      },
    });
  }

  // ==================== Disciplinas ====================

  openCreateDisciplineDrawer(): void {
    this.editingDisciplineId.set(null);
    this.disciplineName.set('');
    this.disciplineCode.set('');
    this.disciplineColorHex.set('#2563EB');
    this.disciplineMode.set('DIRECTED_CLASS');
    this.disciplineIsDefaultOpen.set(false);
    this.disciplineNotes.set('');
    this.disciplineDirty.set(false);
    this.disciplineDrawerOpen.set(true);
  }

  openEditDisciplineDrawer(d: DisciplineDto): void {
    this.editingDisciplineId.set(d.id);
    this.disciplineName.set(d.name);
    this.disciplineCode.set(d.code ?? '');
    this.disciplineColorHex.set(d.colorHex || '#2563EB');
    this.disciplineMode.set(d.disciplineMode);
    this.disciplineIsDefaultOpen.set(d.isDefaultOpen);
    this.disciplineNotes.set(d.notes ?? '');
    this.disciplineDirty.set(false);
    this.disciplineDrawerOpen.set(true);
  }

  saveDiscipline(): void {
    if (!this.disciplineName().trim() || this.isSavingDiscipline()) return;
    const branchId = this.branchContextService.activeBranchId();
    const existingId = this.editingDisciplineId();
    this.isSavingDiscipline.set(true);
    const payload = {
      branchId: branchId ?? null,
      name: this.disciplineName().trim(),
      code: this.disciplineCode().trim() || null,
      colorHex: this.disciplineColorHex(),
      icon: 'fitness',
      disciplineMode: this.disciplineMode(),
      isDefaultOpen: this.disciplineMode() === 'OPEN_AREA' ? this.disciplineIsDefaultOpen() : false,
      notes: this.disciplineNotes().trim() || null,
    };

    const req$ = existingId
      ? this.schedulingService.updateDiscipline(existingId, payload)
      : this.schedulingService.createDiscipline(payload);

    req$.subscribe({
      next: () => {
        this.isSavingDiscipline.set(false);
        this.disciplineDirty.set(false);
        this.disciplineDrawerOpen.set(false);
        this.notificationService?.success(existingId ? 'Disciplina actualizada.' : 'Disciplina creada.');
        this.reloadAll();
      },
      error: () => this.isSavingDiscipline.set(false),
    });
  }

  toggleDisciplineStatus(d: DisciplineDto): void {
    const nextStatus = d.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    this.schedulingService.updateDisciplineStatus(d.id, nextStatus).subscribe({
      next: () => {
        this.notificationService?.success(
          nextStatus === 'ACTIVE' ? 'Disciplina activada.' : 'Disciplina desactivada.'
        );
        this.reloadAll();
      },
    });
  }

  // ==================== Salones ====================

  openCreateSpaceDrawer(): void {
    this.editingSpaceId.set(null);
    this.spaceName.set('');
    this.spaceCapacity.set(null);
    this.spaceNotes.set('');
    this.spaceDirty.set(false);
    this.spaceDrawerOpen.set(true);
  }

  openEditSpaceDrawer(s: ScheduleSpaceDto): void {
    this.editingSpaceId.set(s.id);
    this.spaceName.set(s.name);
    this.spaceCapacity.set(s.capacity ?? null);
    this.spaceNotes.set(s.notes ?? '');
    this.spaceDirty.set(false);
    this.spaceDrawerOpen.set(true);
  }

  saveSpace(): void {
    if (!this.spaceName().trim() || this.isSavingSpace()) return;
    const branchId = this.branchContextService.activeBranchId();
    const existingId = this.editingSpaceId();
    if (!existingId && !branchId) return;

    this.isSavingSpace.set(true);
    const req$ = existingId
      ? this.schedulingService.updateSpace(existingId, {
          name: this.spaceName().trim(),
          capacity: this.spaceCapacity(),
          notes: this.spaceNotes().trim() || null,
        })
      : this.schedulingService.createSpace({
          branchId: branchId!,
          name: this.spaceName().trim(),
          capacity: this.spaceCapacity(),
          notes: this.spaceNotes().trim() || null,
        });

    req$.subscribe({
      next: () => {
        this.isSavingSpace.set(false);
        this.spaceDirty.set(false);
        this.spaceDrawerOpen.set(false);
        this.notificationService?.success(existingId ? 'Salón actualizado.' : 'Salón registrado.');
        this.reloadAll();
      },
      error: () => this.isSavingSpace.set(false),
    });
  }

  toggleSpaceStatus(s: ScheduleSpaceDto): void {
    const nextStatus = s.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    this.schedulingService.updateSpaceStatus(s.id, nextStatus).subscribe({
      next: () => {
        this.notificationService?.success(nextStatus === 'ACTIVE' ? 'Salón activado.' : 'Salón desactivado.');
        this.reloadAll();
      },
    });
  }

  // ==================== Modal Crítico de Archivado ====================

  openArchiveModal(kind: SchedulingArchiveKind, id: string): void {
    this.pendingArchiveKind.set(kind);
    this.pendingArchiveId.set(id);
    this.archiveImpact.set(null);
    this.archiveModalOpen.set(true);
    this.isLoadingArchiveImpact.set(true);

    const req$ =
      kind === 'TEMPLATE'
        ? this.schedulingService.getTemplateLifecycleImpact(id, 'DELETE')
        : kind === 'DISCIPLINE'
          ? this.schedulingService.getDisciplineLifecycleImpact(id, 'DELETE')
          : this.schedulingService.getSpaceLifecycleImpact(id, 'DELETE');

    req$.subscribe({
      next: (impact) => {
        this.archiveImpact.set(impact);
        this.isLoadingArchiveImpact.set(false);
      },
      error: () => {
        this.closeArchiveModal();
        this.notificationService?.error('No se pudo evaluar el impacto antes de archivar.');
      },
    });
  }

  confirmLifecycleExecution(): void {
    const kind = this.pendingArchiveKind();
    const id = this.pendingArchiveId();
    if (!kind || !id || this.isSubmittingArchive()) return;
    this.isSubmittingArchive.set(true);

    const req$ =
      kind === 'TEMPLATE'
        ? this.schedulingService.archiveTemplate(id)
        : kind === 'DISCIPLINE'
          ? this.schedulingService.archiveDiscipline(id)
          : this.schedulingService.archiveSpace(id);

    req$.subscribe({
      next: () => {
        this.isSubmittingArchive.set(false);
        this.closeArchiveModal();
        this.notificationService?.success('Elemento enviado a la Papelera.');
        this.reloadAll();
      },
      error: () => this.isSubmittingArchive.set(false),
    });
  }

  closeArchiveModal(): void {
    this.archiveModalOpen.set(false);
    this.archiveImpact.set(null);
    this.pendingArchiveKind.set(null);
    this.pendingArchiveId.set(null);
    this.isLoadingArchiveImpact.set(false);
    this.isSubmittingArchive.set(false);
  }
}
