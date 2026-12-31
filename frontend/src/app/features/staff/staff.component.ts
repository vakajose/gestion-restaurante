import { CommonModule } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import {
  COMPENSATION_MODE_OPTIONS,
  COMPENSATION_PERIOD_OPTIONS,
  CompensationMode,
  CompensationPeriodUnit,
  CompensationPolicyDto,
  SESSION_VALUATION_BASIS_OPTIONS,
  SETTLEMENT_STATUS_OPTIONS,
  SessionValuationBasis,
  SettlementManualLineRequest,
  SettlementStatus,
  StaffEvaluationSnapshotDto,
  StaffPolicyAssignmentDto,
  StaffSettlementBatchDto,
} from '../../core/models/compensation.models';
import { CalendarShiftDto, DisciplineDto, ShiftCoverageStatus, overlapReasonLabel } from '../../core/models/scheduling.models';
import {
  ENGAGEMENT_TYPE_OPTIONS,
  EngagementType,
  STAFF_CATEGORY_OPTIONS,
  StaffCategory,
  StaffMemberDto,
  StaffStatus,
} from '../../core/models/staff.models';
import { UserSummaryDto } from '../../core/models/user.models';
import { LifecycleImpactDto } from '../../core/models/lifecycle.models';
import { StaffService } from '../../core/services/staff.service';
import { SchedulingService } from '../../core/services/scheduling.service';
import { CompensationService } from '../../core/services/compensation.service';
import { UserService } from '../../core/services/user.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { AttributionService } from '../../core/services/attribution.service';
import { AttributionRule } from '../../core/models/attribution.models';
import { MULTI_ACCESS_CAP_OPTIONS, MultiAccessCapMode } from '../../core/models/compensation.models';
import { AttributionRuleDrawerComponent, presetLabel } from './components/attribution-rule-drawer.component';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  IconComponent,
  LifecycleImpactModalComponent,
  ModalComponent,
  ModuleContextChipsComponent,
  ModuleContextTab,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  TablePaginationComponent,
  UiBadgeColor,
} from '../../shared/components/ui';

export type StaffTab = 'directory' | 'coverage' | 'policies' | 'compensation';
export type CriticalBatchAction = 'PAY' | 'VOID' | 'CREATE_AND_PAY';
export type EvidenceViewMode = 'byShiftAndPlan' | 'byPlan';

interface EditableDisciplinePolicyRow {
  disciplineId: string;
  policyId: string;
}

function toIsoDateLocal(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function formatStaffUiDate(isoDate?: string | null): string {
  if (!isoDate || isoDate.length < 10) return '—';
  const [y, m, d] = isoDate.slice(0, 10).split('-');
  return `${d}/${m}/${y}`;
}

@Component({
  selector: 'app-staff',
  standalone: true,
  imports: [
    AttributionRuleDrawerComponent,
    CommonModule,
    FormsModule,
    RouterLink,
    PageWrapperComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    IconComponent,
    SearchableSelectComponent,
    TablePaginationComponent,
    LifecycleImpactModalComponent,
    ModalComponent,
    ModuleContextChipsComponent,
  ],
  templateUrl: './staff.component.html',
})
export class StaffComponent implements OnInit {
  private readonly staffService = inject(StaffService);
  private readonly schedulingService = inject(SchedulingService);
  private readonly compensationService = inject(CompensationService);
  private readonly attributionService = inject(AttributionService);
  private readonly userService = inject(UserService, { optional: true });
  private readonly branchContextService = inject(BranchContextService);
  private readonly authService = inject(AuthService, { optional: true });
  private readonly notificationService = inject(NotificationService, { optional: true });
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly categoryOptions = STAFF_CATEGORY_OPTIONS;
  readonly engagementTypeOptions = ENGAGEMENT_TYPE_OPTIONS;
  readonly compensationModeOptions = COMPENSATION_MODE_OPTIONS;
  readonly sessionValuationBasisOptions = SESSION_VALUATION_BASIS_OPTIONS;
  readonly multiAccessCapOptions = MULTI_ACCESS_CAP_OPTIONS;
  readonly presetLabel = presetLabel;
  readonly compensationPeriodOptions = COMPENSATION_PERIOD_OPTIONS;
  readonly settlementStatusOptions = SETTLEMENT_STATUS_OPTIONS;

  readonly canWriteStaff = computed<boolean>(() => this.authService?.hasPermission?.('staff:write') ?? true);
  readonly canDeleteStaff = computed<boolean>(() => this.authService?.hasPermission?.('staff:delete') ?? true);
  readonly canReadCompensation = computed<boolean>(
    () =>
      (this.authService?.hasPermission?.('compensation:read') ||
        this.authService?.hasPermission?.('compensation:write')) ??
      true
  );
  readonly canWriteCompensation = computed<boolean>(
    () => this.authService?.hasPermission?.('compensation:write') ?? true
  );
  readonly canApproveCompensation = computed<boolean>(
    () => this.authService?.hasPermission?.('compensation:approve') ?? true
  );

  readonly activeTab = signal<StaffTab>('directory');
  readonly overlapReasonLabel = overlapReasonLabel;
  readonly contextTabs = computed<ModuleContextTab[]>(() => {
    const tabs: ModuleContextTab[] = [
      { key: 'directory', label: 'Colaboradores', icon: 'users-group', testId: 'staff-tab-directory' },
      { key: 'coverage', label: 'Coberturas', icon: 'calendar', testId: 'staff-tab-coverage' },
    ];
    if (this.canReadCompensation()) {
      tabs.push(
        { key: 'policies', label: 'Políticas de Pago', icon: 'tune', testId: 'staff-tab-policies' },
        { key: 'compensation', label: 'Evaluación y Pagos', icon: 'banknote', testId: 'staff-tab-compensation' }
      );
    }
    return tabs;
  });

  onContextTabChange(key: string): void {
    this.setTab(key as StaffTab);
  }

  // ==================== Pestaña 1: Directorio ====================
  readonly staffList = signal<StaffMemberDto[]>([]);
  readonly tenantUsers = signal<UserSummaryDto[]>([]);
  readonly allCurrentAssignments = signal<StaffPolicyAssignmentDto[]>([]);
  readonly isLoadingStaff = signal<boolean>(false);

  readonly filterSearch = signal<string>('');
  readonly filterCategory = signal<StaffCategory | ''>('');
  readonly filterEngagementType = signal<EngagementType | ''>('');
  readonly filterStatus = signal<StaffStatus | ''>('');
  readonly directoryPage = signal<number>(1);
  readonly directoryPageSize = signal<number>(10);

  readonly filteredStaff = computed<StaffMemberDto[]>(() => {
    const query = this.filterSearch().trim().toLowerCase();
    const cat = this.filterCategory();
    const eng = this.filterEngagementType();
    const st = this.filterStatus();
    return this.staffList().filter((s) => {
      if (cat && s.staffCategory !== cat) return false;
      if (eng && s.engagementType !== eng) return false;
      if (st && s.status !== st) return false;
      if (!query) return true;
      const haystack = [
        s.fullName,
        s.documentNumber ?? '',
        s.email ?? '',
        s.specialtySummary ?? '',
        s.linkedUsername ?? '',
      ]
        .join(' ')
        .toLowerCase();
      return haystack.includes(query);
    });
  });

  readonly pagedStaff = computed<StaffMemberDto[]>(() => {
    const all = this.filteredStaff();
    const size = Math.max(1, this.directoryPageSize());
    const maxPage = Math.max(1, Math.ceil(all.length / size));
    const current = Math.min(this.directoryPage(), maxPage);
    const start = (current - 1) * size;
    return all.slice(start, start + size);
  });

  readonly staffSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.staffList().map((s) => ({
      value: s.id,
      label: s.fullName,
      sublabel: `${s.staffCategoryLabel} · ${s.engagementTypeLabel}`,
    }))
  );

  readonly userSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.tenantUsers()
      .filter((u) => u.isActive)
      .map((u) => ({
        value: u.id,
        label: u.fullName ? `${u.fullName} (@${u.username})` : `@${u.username}`,
        sublabel: u.role,
      }))
  );

  // Drawer alta/edición de colaborador + asignación de políticas
  readonly staffDrawerOpen = signal<boolean>(false);
  readonly staffDrawerDirty = signal<boolean>(false);
  readonly isSavingStaff = signal<boolean>(false);
  readonly editingStaffId = signal<string | null>(null);
  readonly formFullName = signal<string>('');
  readonly formDocumentNumber = signal<string>('');
  readonly formPhone = signal<string>('');
  readonly formEmail = signal<string>('');
  readonly formCategory = signal<StaffCategory>('COACH');
  readonly formEngagementType = signal<EngagementType>('INTERNAL');
  readonly formUserId = signal<string>('');
  readonly formSpecialtySummary = signal<string>('');
  readonly formNotes = signal<string>('');
  readonly formGeneralPolicyId = signal<string>('');
  readonly formDisciplinePolicies = signal<EditableDisciplinePolicyRow[]>([]);

  // Modal crítico de archivado
  readonly archiveModalOpen = signal<boolean>(false);
  readonly isLoadingArchiveImpact = signal<boolean>(false);
  readonly isSubmittingArchive = signal<boolean>(false);
  readonly archiveImpact = signal<LifecycleImpactDto | null>(null);
  readonly pendingArchiveStaff = signal<StaffMemberDto | null>(null);

  // ==================== Pestaña 2: Coberturas y Excepciones (Paginada) ====================
  readonly coverageFrom = signal<string>(toIsoDateLocal(new Date(Date.now() - 6 * 86400000)));
  readonly coverageTo = signal<string>(toIsoDateLocal(new Date()));
  readonly coverageStaffId = signal<string>('');
  readonly coverageShifts = signal<CalendarShiftDto[]>([]);
  readonly isLoadingCoverage = signal<boolean>(false);
  readonly coveragePage = signal<number>(0);
  readonly coveragePageSize = signal<number>(10);

  readonly pagedCoverageShifts = computed<CalendarShiftDto[]>(() => {
    const all = this.coverageShifts();
    const size = Math.max(1, this.coveragePageSize());
    const maxPage = Math.max(0, Math.ceil(all.length / size) - 1);
    const current = Math.max(0, Math.min(this.coveragePage(), maxPage));
    const start = current * size;
    return all.slice(start, start + size);
  });

  readonly coverageStats = computed(() => {
    const list = this.coverageShifts();
    return {
      scheduled: list.filter((s) => s.coverageStatus === 'SCHEDULED').length,
      covered: list.filter((s) => s.coverageStatus === 'COVERED').length,
      substituted: list.filter((s) => s.coverageStatus === 'SUBSTITUTED').length,
      absent: list.filter((s) => s.coverageStatus === 'ABSENT').length,
      cancelled: list.filter((s) => s.coverageStatus === 'CANCELLED').length,
    };
  });

  // ==================== Pestaña 3: Catálogo de Políticas de Pago (1:N, Paginada) ====================
  readonly catalogPolicies = signal<CompensationPolicyDto[]>([]);
  readonly isLoadingPolicies = signal<boolean>(false);
  readonly policySearch = signal<string>('');
  readonly policiesActiveOnly = signal<boolean>(false);
  readonly policiesPage = signal<number>(0);
  readonly policiesPageSize = signal<number>(10);

  readonly activeCatalogPolicies = computed<CompensationPolicyDto[]>(() =>
    this.catalogPolicies().filter((p) => p.active)
  );

  readonly filteredCatalogPolicies = computed<CompensationPolicyDto[]>(() => {
    const q = this.policySearch().trim().toLowerCase();
    const onlyAct = this.policiesActiveOnly();
    return this.catalogPolicies().filter((p) => {
      if (onlyAct && !p.active) return false;
      if (!q) return true;
      return `${p.name} ${p.compensationModeLabel} ${p.notes ?? ''}`.toLowerCase().includes(q);
    });
  });

  readonly pagedCatalogPolicies = computed<CompensationPolicyDto[]>(() => {
    const all = this.filteredCatalogPolicies();
    const size = Math.max(1, this.policiesPageSize());
    const maxPage = Math.max(0, Math.ceil(all.length / size) - 1);
    const current = Math.max(0, Math.min(this.policiesPage(), maxPage));
    const start = current * size;
    return all.slice(start, start + size);
  });

  // Drawer Crear/Editar Política Reutilizable
  readonly catalogPolicyDrawerOpen = signal<boolean>(false);
  readonly catalogPolicyDrawerDirty = signal<boolean>(false);
  readonly isSavingCatalogPolicy = signal<boolean>(false);
  readonly editingCatalogPolicyId = signal<string | null>(null);
  readonly catalogPolicyName = signal<string>('');
  readonly catalogPolicyMode = signal<CompensationMode>('SUBSCRIPTION_SESSION_SHARE');
  readonly catalogPolicyPeriodUnit = signal<CompensationPeriodUnit>('MONTHLY');
  readonly catalogPolicyRate = signal<number>(40);
  readonly catalogPolicyBasis = signal<SessionValuationBasis>('EFFECTIVE_ATTENDANCES');
  readonly catalogPolicyWorkingDays = signal<number | null>(null);
  readonly catalogPolicyCap = signal<MultiAccessCapMode>('DAILY_BUDGET_SPLIT');

  readonly attributionRule = signal<AttributionRule | null>(null);
  readonly attributionRuleOpen = signal(false);
  readonly isSavingAttributionRule = signal(false);
  readonly catalogPolicyNotes = signal<string>('');

  readonly selectedModeDescription = computed<string>(
    () => this.compensationModeOptions.find((o) => o.value === this.catalogPolicyMode())?.description ?? ''
  );

  // ==================== Pestaña 4: Evaluación y Pagos ====================
  readonly disciplines = signal<DisciplineDto[]>([]);
  readonly selectedEvalStaffId = signal<string>('');
  readonly staffPickerOpen = signal<boolean>(false);
  readonly evalFrom = signal<string>(toIsoDateLocal(new Date(Date.now() - 14 * 86400000)));
  readonly evalTo = signal<string>(toIsoDateLocal(new Date()));
  readonly evalDisciplineId = signal<string>('');
  readonly evalTimeRange = signal<string>('');
  /** Disciplinas de los turnos del colaborador en el período. `null` si no se pudieron consultar. */
  private readonly evalShiftDisciplineIds = signal<ReadonlySet<string> | null>(new Set());
  readonly evidenceViewMode = signal<EvidenceViewMode>('byShiftAndPlan');
  readonly isLoadingEvaluation = signal<boolean>(false);
  readonly evaluationSnapshot = signal<StaffEvaluationSnapshotDto | null>(null);
  readonly staffAssignmentHistory = signal<StaffPolicyAssignmentDto[]>([]);
  readonly settlements = signal<StaffSettlementBatchDto[]>([]);
  readonly isLoadingSettlements = signal<boolean>(false);
  readonly settlementsPage = signal<number>(0);
  readonly settlementsPageSize = signal<number>(10);

  readonly selectedEvalStaff = computed<StaffMemberDto | null>(
    () => this.staffList().find((s) => s.id === this.selectedEvalStaffId()) ?? null
  );

  readonly availableEvalTimeRanges = computed<string[]>(() => {
    const snap = this.evaluationSnapshot();
    if (!snap) return [];
    const unique = new Set<string>();
    for (const line of snap.lines) {
      if (line.timeRangeLabel) unique.add(line.timeRangeLabel);
    }
    return Array.from(unique).sort();
  });

  readonly evalDisciplineOptions = computed<DisciplineDto[]>(() => {
    const fromShifts = this.evalShiftDisciplineIds();
    if (!fromShifts) return this.disciplines();
    const assigned = new Set<string | null | undefined>(fromShifts);
    for (const a of this.evaluationSnapshot()?.activeAssignments ?? []) assigned.add(a.disciplineId);
    assigned.add(this.evalDisciplineId());
    return this.disciplines().filter((d) => assigned.has(d.id));
  });

  readonly showDisciplineFilter = computed<boolean>(() => {
    const snap = this.evaluationSnapshot();
    if (!snap) return true;
    const hasDisciplineOverrides = (snap.activeAssignments ?? []).some((a) => !!a.disciplineId);
    return snap.appliedMode !== 'FIXED_PERIOD' || hasDisciplineOverrides;
  });

  readonly showTimeRangeFilter = computed<boolean>(() => {
    const mode = this.evaluationSnapshot()?.appliedMode;
    return (
      mode === 'SUBSCRIPTION_SESSION_SHARE' ||
      mode === 'PER_ATTENDEE' ||
      mode === 'HOURLY' ||
      mode === 'FIXED_PER_SHIFT'
    );
  });

  readonly pagedSettlements = computed<StaffSettlementBatchDto[]>(() => {
    const all = this.settlements();
    const size = Math.max(1, this.settlementsPageSize());
    const maxPage = Math.max(0, Math.ceil(all.length / size) - 1);
    const current = Math.max(0, Math.min(this.settlementsPage(), maxPage));
    const start = current * size;
    return all.slice(start, start + size);
  });

  // Drawer de Asignación / Historial de Políticas del Colaborador Evaluado
  readonly assignmentDrawerOpen = signal<boolean>(false);
  readonly isSavingAssignment = signal<boolean>(false);
  readonly assignDisciplineId = signal<string>('');
  readonly assignPolicyId = signal<string>('');
  readonly assignEffectiveFrom = signal<string>(toIsoDateLocal(new Date()));
  readonly assignNotes = signal<string>('');

  // Drawer de Liquidar Período / Editar Pendiente de Pago (con Bonos y Descuentos)
  readonly settlementDrawerOpen = signal<boolean>(false);
  readonly settlementDrawerDirty = signal<boolean>(false);
  readonly isSavingSettlement = signal<boolean>(false);
  readonly editingSettlementBatch = signal<StaffSettlementBatchDto | null>(null);
  readonly manualLines = signal<SettlementManualLineRequest[]>([]);
  readonly newLineType = signal<'MANUAL_BONUS' | 'MANUAL_DEDUCTION'>('MANUAL_BONUS');
  readonly newLineConcept = signal<string>('');
  readonly newLineAmount = signal<number>(0);
  readonly settlementNotes = signal<string>('');

  readonly manualLinesNetTotal = computed<number>(() =>
    this.manualLines().reduce(
      (sum, line) => sum + (line.itemType === 'MANUAL_DEDUCTION' ? -Math.abs(line.amount) : Math.abs(line.amount)),
      0
    )
  );

  readonly previewSettlementFinal = computed<number>(() => {
    const base = this.editingSettlementBatch()
      ? this.editingSettlementBatch()!.calculatedAmount
      : (this.evaluationSnapshot()?.suggestedAmount ?? 0);
    return Math.max(0, Number((base + this.manualLinesNetTotal()).toFixed(2)));
  });

  // Drawer Visor de Evidencia Inmutable de Corte Histórico
  readonly evidenceDrawerOpen = signal<boolean>(false);
  readonly isLoadingEvidence = signal<boolean>(false);
  readonly selectedEvidenceBatch = signal<StaffSettlementBatchDto | null>(null);

  // Modal Crítico de Pago / Anulación
  readonly criticalModalOpen = signal<boolean>(false);
  readonly isSubmittingCritical = signal<boolean>(false);
  readonly pendingCriticalBatch = signal<StaffSettlementBatchDto | null>(null);
  readonly pendingCriticalAction = signal<CriticalBatchAction | null>(null);

  private lastLoadedBranchId: string | null | undefined = undefined;

  constructor() {
    effect((onCleanup) => {
      const staffMemberId = this.selectedEvalStaffId();
      if (this.activeTab() !== 'compensation' || !staffMemberId) return;
      const request = this.schedulingService
        .getCalendar({
          branchId: this.branchContextService.activeBranchId(),
          staffMemberId,
          from: this.evalFrom(),
          to: this.evalTo(),
        })
        .subscribe({
          next: (shifts) => this.evalShiftDisciplineIds.set(new Set(shifts.map((s) => s.disciplineId))),
          error: () => this.evalShiftDisciplineIds.set(null),
        });
      onCleanup(() => request.unsubscribe());
    });
    effect(() => {
      const branchId = this.branchContextService.activeBranchId();
      if (this.lastLoadedBranchId === undefined) return;
      if (branchId !== this.lastLoadedBranchId) {
        this.lastLoadedBranchId = branchId;
        untracked(() => this.reloadForBranch());
      }
    });
  }

  ngOnInit(): void {
    this.lastLoadedBranchId = this.branchContextService.activeBranchId();
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const tab = params.get('tab');
      if (tab === 'directory' || tab === 'coverage' || tab === 'policies' || tab === 'compensation') {
        this.activeTab.set(tab);
      }
    });
    this.reloadForBranch();
  }

  setTab(tab: StaffTab): void {
    this.activeTab.set(tab);
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab },
      queryParamsHandling: 'merge',
    });
    if (tab === 'coverage') {
      this.loadCoverage();
    } else if (tab === 'policies') {
      this.loadCatalogPolicies();
    } else if (tab === 'compensation') {
      this.loadCompensationContext();
    }
  }

  reloadForBranch(): void {
    this.loadStaff();
    this.loadTenantUsersIfAllowed();
    this.loadDisciplines();
    if (this.canReadCompensation()) {
      this.loadCatalogPolicies();
      this.loadAllCurrentAssignments();
      this.loadAttributionRule();
    }
    if (this.activeTab() === 'coverage') {
      this.loadCoverage();
    } else if (this.activeTab() === 'compensation') {
      this.loadCompensationContext();
    }
  }

  loadStaff(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.isLoadingStaff.set(true);
    this.staffService.listStaff({ branchId }).subscribe({
      next: (rows) => {
        this.staffList.set(rows);
        this.isLoadingStaff.set(false);
        if (!this.selectedEvalStaffId() && rows.length > 0) {
          this.selectedEvalStaffId.set(rows[0].id);
          if (this.activeTab() === 'compensation') {
            this.loadCompensationContext();
          }
        }
      },
      error: () => this.isLoadingStaff.set(false),
    });
  }

  loadCatalogPolicies(): void {
    this.isLoadingPolicies.set(true);
    this.compensationService.listCatalogPolicies(false).subscribe({
      next: (rows) => {
        this.catalogPolicies.set(rows ?? []);
        this.isLoadingPolicies.set(false);
      },
      error: () => this.isLoadingPolicies.set(false),
    });
  }

  loadAttributionRule(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.attributionRule.set(null);
    if (!branchId) return;
    this.attributionService.getRule(branchId).subscribe({
      next: (rule) => this.attributionRule.set(rule),
      error: () => undefined,
    });
  }

  saveAttributionRule(rule: AttributionRule): void {
    const branchId = this.branchContextService.activeBranchId();
    if (!branchId) return;
    this.isSavingAttributionRule.set(true);
    this.attributionService.saveRule(branchId, rule).subscribe({
      next: (saved) => {
        this.attributionRule.set(saved);
        this.isSavingAttributionRule.set(false);
        this.attributionRuleOpen.set(false);
        this.notificationService?.success('Regla de ingresos guardada.');
      },
      error: () => this.isSavingAttributionRule.set(false),
    });
  }

  loadAllCurrentAssignments(): void {
    this.compensationService.listAssignments(null, false).subscribe({
      next: (rows) => this.allCurrentAssignments.set(rows ?? []),
      error: () => undefined,
    });
  }

  assignmentsForStaff(staffId: string): StaffPolicyAssignmentDto[] {
    return this.allCurrentAssignments().filter((a) => a.staffMemberId === staffId && a.current);
  }

  private loadTenantUsersIfAllowed(): void {
    if (!this.userService || (this.authService && !this.authService.hasPermission('users:read'))) {
      return;
    }
    this.userService.getUsers().subscribe({
      next: (rows) => this.tenantUsers.set(rows ?? []),
      error: () => undefined,
    });
  }

  private loadDisciplines(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.schedulingService.listDisciplines(branchId, 'ACTIVE').subscribe({
      next: (rows) => this.disciplines.set(rows ?? []),
      error: () => undefined,
    });
  }

  getInitials(name?: string | null): string {
    if (!name) return '?';
    const parts = name.trim().split(/\s+/);
    return (parts[0]?.[0] ?? '') + (parts[1]?.[0] ?? parts[0]?.[1] ?? '');
  }

  formatDate(isoDate?: string | null): string {
    return formatStaffUiDate(isoDate);
  }

  formatTime(value?: string | null): string {
    return value ? value.slice(0, 5) : '—';
  }

  formatPolicyRate(mode: CompensationMode, rateAmount: number, periodUnitLabel?: string | null): string {
    if (mode === 'MANUAL_ONLY') return 'Manual';
    if (mode === 'SUBSCRIPTION_SESSION_SHARE') return `${rateAmount.toFixed(2)}% del valor de sesión`;
    if (mode === 'FIXED_PERIOD') return `Bs. ${rateAmount.toFixed(2)} (${periodUnitLabel || 'Período'})`;
    if (mode === 'HOURLY') return `Bs. ${rateAmount.toFixed(2)} / hora`;
    if (mode === 'FIXED_PER_SHIFT') return `Bs. ${rateAmount.toFixed(2)} / turno`;
    return `Bs. ${rateAmount.toFixed(2)} / asistente`;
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

  settlementBadgeColor(status: SettlementStatus): UiBadgeColor {
    switch (status) {
      case 'PAID':
        return 'success';
      case 'APPROVED':
        return 'warning';
      case 'VOIDED':
        return 'error';
      default:
        return 'info';
    }
  }

  // ==================== Colaboradores (Alta / Edición + Políticas) ====================

  openCreateStaffDrawer(): void {
    this.editingStaffId.set(null);
    this.formFullName.set('');
    this.formDocumentNumber.set('');
    this.formPhone.set('');
    this.formEmail.set('');
    this.formCategory.set('COACH');
    this.formEngagementType.set('INTERNAL');
    this.formUserId.set('');
    this.formSpecialtySummary.set('');
    this.formNotes.set('');
    this.formGeneralPolicyId.set('');
    this.formDisciplinePolicies.set([]);
    this.staffDrawerDirty.set(false);
    this.staffDrawerOpen.set(true);
  }

  openEditStaffDrawer(staff: StaffMemberDto): void {
    this.editingStaffId.set(staff.id);
    this.formFullName.set(staff.fullName);
    this.formDocumentNumber.set(staff.documentNumber ?? '');
    this.formPhone.set(staff.phone ?? '');
    this.formEmail.set(staff.email ?? '');
    this.formCategory.set(staff.staffCategory);
    this.formEngagementType.set(staff.engagementType);
    this.formUserId.set(staff.userId ?? '');
    this.formSpecialtySummary.set(staff.specialtySummary ?? '');
    this.formNotes.set(staff.notes ?? '');

    const current = this.assignmentsForStaff(staff.id);
    const general = current.find((a) => !a.disciplineId);
    this.formGeneralPolicyId.set(general?.policyId ?? '');
    this.formDisciplinePolicies.set(
      current
        .filter((a) => !!a.disciplineId)
        .map((a) => ({ disciplineId: a.disciplineId!, policyId: a.policyId }))
    );

    this.staffDrawerDirty.set(false);
    this.staffDrawerOpen.set(true);
  }

  addDisciplinePolicyRow(): void {
    this.formDisciplinePolicies.update((rows) => [...rows, { disciplineId: '', policyId: '' }]);
    this.staffDrawerDirty.set(true);
  }

  updateDisciplinePolicyRow(idx: number, patch: Partial<EditableDisciplinePolicyRow>): void {
    this.formDisciplinePolicies.update((rows) => rows.map((r, i) => (i === idx ? { ...r, ...patch } : r)));
    this.staffDrawerDirty.set(true);
  }

  removeDisciplinePolicyRow(idx: number): void {
    this.formDisciplinePolicies.update((rows) => rows.filter((_, i) => i !== idx));
    this.staffDrawerDirty.set(true);
  }

  saveStaffMember(): void {
    if (!this.formFullName().trim() || this.isSavingStaff()) return;
    const branchId = this.branchContextService.activeBranchId();
    const existingId = this.editingStaffId();
    this.isSavingStaff.set(true);

    const payload = {
      branchId: branchId ?? null,
      userId: this.formUserId() || null,
      fullName: this.formFullName().trim(),
      documentNumber: this.formDocumentNumber().trim() || null,
      phone: this.formPhone().trim() || null,
      email: this.formEmail().trim() || null,
      staffCategory: this.formCategory(),
      engagementType: this.formEngagementType(),
      specialtySummary: this.formSpecialtySummary().trim() || null,
      notes: this.formNotes().trim() || null,
    };

    const req$ = existingId
      ? this.staffService.updateStaffMember(existingId, payload)
      : this.staffService.createStaffMember(payload);

    req$.subscribe({
      next: (savedStaff) => {
        this.syncStaffPoliciesAfterSave(savedStaff.id, branchId).subscribe({
          next: () => {
            this.isSavingStaff.set(false);
            this.staffDrawerDirty.set(false);
            this.staffDrawerOpen.set(false);
            this.notificationService?.success(
              existingId ? 'Ficha y políticas del colaborador actualizadas.' : 'Colaborador registrado.'
            );
            this.loadStaff();
            if (this.canReadCompensation()) {
              this.loadAllCurrentAssignments();
              this.loadCatalogPolicies();
            }
          },
          error: () => {
            this.isSavingStaff.set(false);
            this.loadStaff();
          },
        });
      },
      error: () => this.isSavingStaff.set(false),
    });
  }

  private syncStaffPoliciesAfterSave(staffId: string, branchId: string | null) {
    if (!this.canWriteCompensation() && !this.canWriteStaff()) {
      return of([]);
    }
    const existing = this.assignmentsForStaff(staffId);
    const ops = [];

    // 1. Política general
    const desiredGeneral = this.formGeneralPolicyId();
    const existingGeneral = existing.find((a) => !a.disciplineId);
    if (desiredGeneral && existingGeneral?.policyId !== desiredGeneral) {
      ops.push(
        this.compensationService.assignPolicy({
          branchId,
          staffMemberId: staffId,
          disciplineId: null,
          policyId: desiredGeneral,
        })
      );
    } else if (!desiredGeneral && existingGeneral) {
      ops.push(this.compensationService.endAssignment(existingGeneral.id));
    }

    // 2. Excepciones por disciplina
    const validRows = this.formDisciplinePolicies().filter((r) => !!r.disciplineId && !!r.policyId);
    const desiredByDisc = new Map<string, string>();
    for (const r of validRows) {
      desiredByDisc.set(r.disciplineId, r.policyId);
    }

    for (const oldDisc of existing.filter((a) => !!a.disciplineId)) {
      if (!desiredByDisc.has(oldDisc.disciplineId!)) {
        ops.push(this.compensationService.endAssignment(oldDisc.id));
      }
    }

    for (const [discId, polId] of desiredByDisc.entries()) {
      const prev = existing.find((a) => a.disciplineId === discId);
      if (prev?.policyId !== polId) {
        ops.push(
          this.compensationService.assignPolicy({
            branchId,
            staffMemberId: staffId,
            disciplineId: discId,
            policyId: polId,
          })
        );
      }
    }

    return ops.length > 0 ? forkJoin(ops) : of([]);
  }

  toggleStaffStatus(staff: StaffMemberDto): void {
    const nextStatus: StaffStatus = staff.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    this.staffService.updateStatus(staff.id, nextStatus).subscribe({
      next: () => {
        this.notificationService?.success(
          nextStatus === 'ACTIVE' ? 'Colaborador reactivado.' : 'Colaborador desactivado.'
        );
        this.loadStaff();
      },
    });
  }

  openArchiveStaffModal(staff: StaffMemberDto): void {
    this.pendingArchiveStaff.set(staff);
    this.archiveImpact.set(null);
    this.archiveModalOpen.set(true);
    this.isLoadingArchiveImpact.set(true);

    this.staffService.getLifecycleImpact(staff.id, 'DELETE').subscribe({
      next: (impact) => {
        this.archiveImpact.set(impact);
        this.isLoadingArchiveImpact.set(false);
      },
      error: () => {
        this.closeArchiveStaffModal();
        this.notificationService?.error('No se pudo evaluar el impacto antes de archivar al colaborador.');
      },
    });
  }

  confirmArchiveStaff(): void {
    const staff = this.pendingArchiveStaff();
    if (!staff || this.isSubmittingArchive()) return;
    this.isSubmittingArchive.set(true);
    this.staffService.archiveStaffMember(staff.id).subscribe({
      next: () => {
        this.isSubmittingArchive.set(false);
        this.closeArchiveStaffModal();
        this.notificationService?.success(`"${staff.fullName}" enviado a la Papelera.`);
        this.loadStaff();
      },
      error: () => this.isSubmittingArchive.set(false),
    });
  }

  closeArchiveStaffModal(): void {
    this.archiveModalOpen.set(false);
    this.archiveImpact.set(null);
    this.pendingArchiveStaff.set(null);
    this.isLoadingArchiveImpact.set(false);
    this.isSubmittingArchive.set(false);
  }

  // ==================== Coberturas y Excepciones ====================

  loadCoverage(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.isLoadingCoverage.set(true);
    this.schedulingService
      .getCalendar({
        branchId,
        from: this.coverageFrom(),
        to: this.coverageTo(),
        staffMemberId: this.coverageStaffId() || null,
      })
      .subscribe({
        next: (rows) => {
          this.coverageShifts.set(
            [...rows].sort((a, b) => a.shiftDate.localeCompare(b.shiftDate) || a.startTime.localeCompare(b.startTime))
          );
          this.coveragePage.set(0);
          this.isLoadingCoverage.set(false);
        },
        error: () => this.isLoadingCoverage.set(false),
      });
  }

  // ==================== Catálogo de Políticas de Pago (1:N) ====================

  openCreateCatalogPolicyDrawer(): void {
    this.editingCatalogPolicyId.set(null);
    this.catalogPolicyName.set('');
    this.catalogPolicyMode.set('SUBSCRIPTION_SESSION_SHARE');
    this.catalogPolicyPeriodUnit.set('MONTHLY');
    this.catalogPolicyRate.set(40);
    this.catalogPolicyBasis.set('EFFECTIVE_ATTENDANCES');
    this.catalogPolicyWorkingDays.set(null);
    this.catalogPolicyCap.set('DAILY_BUDGET_SPLIT');
    this.catalogPolicyNotes.set('');
    this.catalogPolicyDrawerDirty.set(false);
    this.catalogPolicyDrawerOpen.set(true);
  }

  openEditCatalogPolicyDrawer(pol: CompensationPolicyDto): void {
    this.editingCatalogPolicyId.set(pol.id);
    this.catalogPolicyName.set(pol.name);
    this.catalogPolicyMode.set(pol.compensationMode);
    this.catalogPolicyPeriodUnit.set(pol.periodUnit ?? 'MONTHLY');
    this.catalogPolicyRate.set(pol.rateAmount);
    this.catalogPolicyBasis.set(pol.config?.sessionValuationBasis ?? 'EFFECTIVE_ATTENDANCES');
    this.catalogPolicyWorkingDays.set(pol.config?.workingDaysDivisor ?? null);
    this.catalogPolicyCap.set(pol.config?.multiAccessCapMode ?? 'DAILY_BUDGET_SPLIT');
    this.catalogPolicyNotes.set(pol.notes ?? '');
    this.catalogPolicyDrawerDirty.set(false);
    this.catalogPolicyDrawerOpen.set(true);
  }

  saveCatalogPolicy(): void {
    if (!this.catalogPolicyName().trim() || this.isSavingCatalogPolicy()) return;
    const branchId = this.branchContextService.activeBranchId();
    const editingId = this.editingCatalogPolicyId();
    const mode = this.catalogPolicyMode();
    this.isSavingCatalogPolicy.set(true);

    const payload = {
      branchId: branchId ?? null,
      name: this.catalogPolicyName().trim(),
      compensationMode: mode,
      periodUnit: mode === 'FIXED_PERIOD' ? this.catalogPolicyPeriodUnit() : null,
      rateAmount: mode === 'MANUAL_ONLY' ? 0 : Math.max(0, Number(this.catalogPolicyRate()) || 0),
      config:
        mode === 'SUBSCRIPTION_SESSION_SHARE'
          ? {
              sessionValuationBasis: this.catalogPolicyBasis(),
              workingDaysDivisor:
                this.catalogPolicyBasis() === 'ASSIGNED_CAPACITY' && this.catalogPolicyWorkingDays()
                  ? Math.max(1, Number(this.catalogPolicyWorkingDays()))
                  : null,
              ...(this.catalogPolicyBasis() === 'ASSIGNED_CAPACITY'
                ? { multiAccessCapMode: this.catalogPolicyCap() }
                : {}),
            }
          : null,
      notes: this.catalogPolicyNotes().trim() || null,
    };

    const req$ = editingId
      ? this.compensationService.updateCatalogPolicy(editingId, payload)
      : this.compensationService.createCatalogPolicy(payload);

    req$.subscribe({
      next: () => {
        this.isSavingCatalogPolicy.set(false);
        this.catalogPolicyDrawerDirty.set(false);
        this.catalogPolicyDrawerOpen.set(false);
        this.notificationService?.success(
          editingId ? 'Política de pago actualizada.' : 'Política de pago creada en el catálogo.'
        );
        this.loadCatalogPolicies();
        this.loadAllCurrentAssignments();
        if (this.activeTab() === 'compensation' && this.selectedEvalStaffId()) {
          this.runEvaluation();
        }
      },
      error: () => this.isSavingCatalogPolicy.set(false),
    });
  }

  toggleCatalogPolicyStatus(pol: CompensationPolicyDto): void {
    this.compensationService.updateCatalogPolicyStatus(pol.id, !pol.active).subscribe({
      next: () => {
        this.notificationService?.success(!pol.active ? 'Política activada.' : 'Política desactivada.');
        this.loadCatalogPolicies();
      },
    });
  }

  deleteCatalogPolicy(pol: CompensationPolicyDto): void {
    this.compensationService.deleteCatalogPolicy(pol.id).subscribe({
      next: () => {
        this.notificationService?.success(`Política "${pol.name}" archivada.`);
        this.loadCatalogPolicies();
      },
    });
  }

  // ==================== Evaluación y Pagos ====================

  loadCompensationContext(): void {
    this.loadSettlements();
    if (this.selectedEvalStaffId()) {
      this.runEvaluation();
      this.loadAssignmentHistoryForSelectedStaff();
    }
  }

  onEvalStaffChanged(staffId: string): void {
    this.selectedEvalStaffId.set(staffId);
    this.staffPickerOpen.set(false);
    this.evalDisciplineId.set('');
    this.evalTimeRange.set('');
    if (staffId) {
      this.runEvaluation();
      this.loadAssignmentHistoryForSelectedStaff();
      this.loadSettlements();
    } else {
      this.evaluationSnapshot.set(null);
      this.staffAssignmentHistory.set([]);
    }
  }

  applySuggestedCutDate(): void {
    const nextFrom = this.evaluationSnapshot()?.suggestedNextFromDate;
    if (!nextFrom) return;
    this.evalFrom.set(nextFrom);
    if (this.evalTo() < nextFrom) {
      this.evalTo.set(toIsoDateLocal(new Date()));
    }
    this.runEvaluation();
  }

  loadAssignmentHistoryForSelectedStaff(): void {
    const staffId = this.selectedEvalStaffId();
    if (!staffId) return;
    this.compensationService.listAssignments(staffId, true).subscribe({
      next: (rows) => this.staffAssignmentHistory.set(rows ?? []),
      error: () => undefined,
    });
  }

  runEvaluation(): void {
    const staffId = this.selectedEvalStaffId();
    if (!staffId) return;
    const branchId = this.branchContextService.activeBranchId();
    this.isLoadingEvaluation.set(true);
    this.compensationService
      .evaluateStaff({
        branchId,
        staffMemberId: staffId,
        from: this.evalFrom(),
        to: this.evalTo(),
        disciplineId: this.evalDisciplineId() || null,
        timeRangeLabel: this.evalTimeRange() || null,
      })
      .subscribe({
        next: (snap) => {
          this.evaluationSnapshot.set(snap);
          this.isLoadingEvaluation.set(false);
        },
        error: () => this.isLoadingEvaluation.set(false),
      });
  }

  loadSettlements(): void {
    const branchId = this.branchContextService.activeBranchId();
    this.isLoadingSettlements.set(true);
    this.compensationService
      .listSettlements({
        branchId,
        staffMemberId: this.selectedEvalStaffId() || null,
      })
      .subscribe({
        next: (rows) => {
          this.settlements.set(rows ?? []);
          this.settlementsPage.set(0);
          this.isLoadingSettlements.set(false);
        },
        error: () => this.isLoadingSettlements.set(false),
      });
  }

  // Drawer de Asignación & Historial de Políticas del Colaborador
  openAssignmentDrawer(): void {
    if (!this.selectedEvalStaffId()) return;
    this.assignDisciplineId.set('');
    this.assignPolicyId.set(this.activeCatalogPolicies()[0]?.id ?? '');
    this.assignEffectiveFrom.set(toIsoDateLocal(new Date()));
    this.assignNotes.set('');
    this.loadAssignmentHistoryForSelectedStaff();
    this.assignmentDrawerOpen.set(true);
  }

  saveStaffAssignment(): void {
    const staffId = this.selectedEvalStaffId();
    const policyId = this.assignPolicyId();
    if (!staffId || !policyId || this.isSavingAssignment()) return;

    this.isSavingAssignment.set(true);
    this.compensationService
      .assignPolicy({
        branchId: this.branchContextService.activeBranchId(),
        staffMemberId: staffId,
        disciplineId: this.assignDisciplineId() || null,
        policyId,
        effectiveFrom: this.assignEffectiveFrom() || null,
        notes: this.assignNotes().trim() || null,
      })
      .subscribe({
        next: () => {
          this.isSavingAssignment.set(false);
          this.notificationService?.success('Política asignada. El historial anterior se conservó intacto.');
          this.loadAllCurrentAssignments();
          this.loadCatalogPolicies();
          this.loadAssignmentHistoryForSelectedStaff();
          this.runEvaluation();
        },
        error: () => this.isSavingAssignment.set(false),
      });
  }

  endStaffAssignment(assignmentId: string): void {
    this.compensationService.endAssignment(assignmentId).subscribe({
      next: () => {
        this.notificationService?.success('Asignación cerrada en el historial.');
        this.loadAllCurrentAssignments();
        this.loadCatalogPolicies();
        this.loadAssignmentHistoryForSelectedStaff();
        this.runEvaluation();
      },
    });
  }

  // Drawer Liquidar Período / Editar Pendiente de Pago (Bonos & Descuentos)
  openCreateSettlementDrawer(): void {
    if (!this.selectedEvalStaffId()) return;
    this.editingSettlementBatch.set(null);
    this.manualLines.set([]);
    this.newLineType.set('MANUAL_BONUS');
    this.newLineConcept.set('');
    this.newLineAmount.set(0);
    this.settlementNotes.set('');
    this.settlementDrawerDirty.set(false);
    this.settlementDrawerOpen.set(true);
  }

  openEditSettlementDrawer(batch: StaffSettlementBatchDto): void {
    this.editingSettlementBatch.set(batch);
    const existingLines: SettlementManualLineRequest[] = (batch.items ?? [])
      .filter((i) => i.itemType === 'MANUAL_BONUS' || i.itemType === 'MANUAL_DEDUCTION')
      .map((i) => ({
        itemType: i.itemType as 'MANUAL_BONUS' | 'MANUAL_DEDUCTION',
        concept: i.disciplineName || i.notes || i.itemTypeLabel,
        amount: Math.abs(i.finalAmount),
      }));
    if (existingLines.length === 0 && batch.manualAdjustment !== 0) {
      existingLines.push({
        itemType: batch.manualAdjustment < 0 ? 'MANUAL_DEDUCTION' : 'MANUAL_BONUS',
        concept: batch.notes || 'Ajuste manual',
        amount: Math.abs(batch.manualAdjustment),
      });
    }
    this.manualLines.set(existingLines);
    this.newLineType.set('MANUAL_BONUS');
    this.newLineConcept.set('');
    this.newLineAmount.set(0);
    this.settlementNotes.set(batch.notes ?? '');
    this.settlementDrawerDirty.set(false);
    this.settlementDrawerOpen.set(true);
  }

  addManualLine(
    type: 'MANUAL_BONUS' | 'MANUAL_DEDUCTION' = this.newLineType(),
    concept: string = this.newLineConcept(),
    amount: number = this.newLineAmount()
  ): void {
    const cleanConcept = concept.trim();
    const numericAmount = Number(amount);
    if (!cleanConcept || !numericAmount || numericAmount <= 0) return;
    this.manualLines.update((list) => [
      ...list,
      { itemType: type, concept: cleanConcept, amount: Number(numericAmount.toFixed(2)) },
    ]);
    this.newLineConcept.set('');
    this.newLineAmount.set(0);
    this.settlementDrawerDirty.set(true);
  }

  removeManualLine(index: number): void {
    this.manualLines.update((list) => list.filter((_, i) => i !== index));
    this.settlementDrawerDirty.set(true);
  }

  requestDirectPayFromDrawer(): void {
    this.pendingCriticalBatch.set(null);
    this.pendingCriticalAction.set('CREATE_AND_PAY');
    this.criticalModalOpen.set(true);
  }

  saveSettlementBatch(markAsPaid = false): void {
    const branchId = this.branchContextService.activeBranchId();
    const staffId = this.selectedEvalStaffId();
    const editing = this.editingSettlementBatch();
    if (this.isSavingSettlement()) return;
    if (!editing && (!branchId || !staffId)) return;

    this.isSavingSettlement.set(true);
    const req$ = editing
      ? this.compensationService.updateSettlementDraft(editing.id, {
          notes: this.settlementNotes().trim() || null,
          manualLines: this.manualLines(),
        })
      : this.compensationService.createSettlementBatch({
          branchId: branchId!,
          staffMemberId: staffId,
          periodFrom: this.evalFrom(),
          periodTo: this.evalTo(),
          disciplineId: this.evalDisciplineId() || null,
          markAsPaid,
          notes: this.settlementNotes().trim() || null,
          manualLines: this.manualLines(),
        });

    req$.subscribe({
      next: () => {
        this.isSavingSettlement.set(false);
        this.isSubmittingCritical.set(false);
        this.settlementDrawerDirty.set(false);
        this.settlementDrawerOpen.set(false);
        this.closeCriticalBatchModal();
        this.notificationService?.success(
          editing
            ? 'Corte pendiente actualizado.'
            : markAsPaid
              ? 'Liquidación confirmada y marcada como pagada.'
              : 'Liquidación guardada como Pendiente de pago.'
        );
        this.loadSettlements();
        this.runEvaluation();
      },
      error: () => {
        this.isSavingSettlement.set(false);
        this.isSubmittingCritical.set(false);
      },
    });
  }

  // Visor de Evidencia Inmutable
  openEvidenceDrawer(batch: StaffSettlementBatchDto): void {
    this.selectedEvidenceBatch.set(batch);
    this.evidenceDrawerOpen.set(true);
    this.isLoadingEvidence.set(true);
    this.compensationService.getSettlementBatch(batch.id).subscribe({
      next: (full) => {
        this.selectedEvidenceBatch.set(full);
        this.isLoadingEvidence.set(false);
      },
      error: () => this.isLoadingEvidence.set(false),
    });
  }

  openCriticalBatchModal(batch: StaffSettlementBatchDto, action: 'PAY' | 'VOID'): void {
    this.pendingCriticalBatch.set(batch);
    this.pendingCriticalAction.set(action);
    this.criticalModalOpen.set(true);
  }

  confirmCriticalBatchAction(): void {
    const action = this.pendingCriticalAction();
    if (!action || this.isSubmittingCritical()) return;

    if (action === 'CREATE_AND_PAY') {
      this.isSubmittingCritical.set(true);
      this.saveSettlementBatch(true);
      return;
    }

    const batch = this.pendingCriticalBatch();
    if (!batch) return;

    this.isSubmittingCritical.set(true);
    const req$ =
      action === 'PAY'
        ? this.compensationService.paySettlement(batch.id)
        : this.compensationService.voidSettlement(batch.id);

    req$.subscribe({
      next: () => {
        this.isSubmittingCritical.set(false);
        this.closeCriticalBatchModal();
        this.notificationService?.success(
          action === 'PAY' ? 'Liquidación marcada como pagada.' : 'Liquidación anulada.'
        );
        this.loadSettlements();
        this.runEvaluation();
      },
      error: () => this.isSubmittingCritical.set(false),
    });
  }

  closeCriticalBatchModal(): void {
    this.criticalModalOpen.set(false);
    this.pendingCriticalBatch.set(null);
    this.pendingCriticalAction.set(null);
    this.isSubmittingCritical.set(false);
  }
}
