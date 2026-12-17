import { CommonModule } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  COMPENSATION_MODE_OPTIONS,
  COMPENSATION_PERIOD_OPTIONS,
  CompensationMode,
  CompensationPeriodUnit,
  SETTLEMENT_STATUS_OPTIONS,
  SettlementStatus,
  StaffCompensationPolicyDto,
  StaffEvaluationSnapshotDto,
  StaffSettlementBatchDto,
} from '../../core/models/compensation.models';
import { CalendarShiftDto, DisciplineDto, ShiftCoverageStatus } from '../../core/models/scheduling.models';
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
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  IconComponent,
  LifecycleImpactModalComponent,
  ModalComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  TablePaginationComponent,
  UiBadgeColor,
} from '../../shared/components/ui';

export type StaffTab = 'directory' | 'coverage' | 'compensation';
export type CriticalBatchAction = 'PAY' | 'VOID';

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
  ],
  templateUrl: './staff.component.html',
})
export class StaffComponent implements OnInit {
  private readonly staffService = inject(StaffService);
  private readonly schedulingService = inject(SchedulingService);
  private readonly compensationService = inject(CompensationService);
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

  // ==================== Pestaña 1: Directorio ====================
  readonly staffList = signal<StaffMemberDto[]>([]);
  readonly tenantUsers = signal<UserSummaryDto[]>([]);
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

  // Drawer alta/edición de colaborador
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

  // Modal crítico de archivado
  readonly archiveModalOpen = signal<boolean>(false);
  readonly isLoadingArchiveImpact = signal<boolean>(false);
  readonly isSubmittingArchive = signal<boolean>(false);
  readonly archiveImpact = signal<LifecycleImpactDto | null>(null);
  readonly pendingArchiveStaff = signal<StaffMemberDto | null>(null);

  // ==================== Pestaña 2: Coberturas y Excepciones ====================
  readonly coverageFrom = signal<string>(toIsoDateLocal(new Date(Date.now() - 6 * 86400000)));
  readonly coverageTo = signal<string>(toIsoDateLocal(new Date()));
  readonly coverageStaffId = signal<string>('');
  readonly coverageShifts = signal<CalendarShiftDto[]>([]);
  readonly isLoadingCoverage = signal<boolean>(false);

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

  // ==================== Pestaña 3: Evaluación y Pagos ====================
  readonly disciplines = signal<DisciplineDto[]>([]);
  readonly selectedEvalStaffId = signal<string>('');
  readonly evalFrom = signal<string>(toIsoDateLocal(new Date(Date.now() - 14 * 86400000)));
  readonly evalTo = signal<string>(toIsoDateLocal(new Date()));
  readonly evalDisciplineId = signal<string>('');
  readonly isLoadingEvaluation = signal<boolean>(false);
  readonly evaluationSnapshot = signal<StaffEvaluationSnapshotDto | null>(null);
  readonly staffPolicies = signal<StaffCompensationPolicyDto[]>([]);
  readonly settlements = signal<StaffSettlementBatchDto[]>([]);
  readonly isLoadingSettlements = signal<boolean>(false);

  // Drawer de Política de Compensación
  readonly policyDrawerOpen = signal<boolean>(false);
  readonly policyDrawerDirty = signal<boolean>(false);
  readonly isSavingPolicy = signal<boolean>(false);
  readonly policyDisciplineId = signal<string>('');
  readonly policyMode = signal<CompensationMode>('MANUAL_ONLY');
  readonly policyPeriodUnit = signal<CompensationPeriodUnit>('MONTHLY');
  readonly policyRateAmount = signal<number>(0);
  readonly policyEffectiveFrom = signal<string>(toIsoDateLocal(new Date()));
  readonly policyNotes = signal<string>('');

  // Drawer de Borrador de Liquidación
  readonly settlementDrawerOpen = signal<boolean>(false);
  readonly settlementDrawerDirty = signal<boolean>(false);
  readonly isSavingSettlement = signal<boolean>(false);
  readonly editingSettlementBatchId = signal<string | null>(null);
  readonly settlementAdjustment = signal<number>(0);
  readonly settlementNotes = signal<string>('');

  // Modal crítico de Pago / Anulación
  readonly criticalModalOpen = signal<boolean>(false);
  readonly isSubmittingCritical = signal<boolean>(false);
  readonly pendingCriticalBatch = signal<StaffSettlementBatchDto | null>(null);
  readonly pendingCriticalAction = signal<CriticalBatchAction | null>(null);

  private lastLoadedBranchId: string | null | undefined = undefined;

  constructor() {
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
      if (tab === 'directory' || tab === 'coverage' || tab === 'compensation') {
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
    } else if (tab === 'compensation') {
      this.loadCompensationContext();
    }
  }

  reloadForBranch(): void {
    this.loadStaff();
    this.loadTenantUsersIfAllowed();
    this.loadDisciplines();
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
        }
      },
      error: () => this.isLoadingStaff.set(false),
    });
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

  formatDate(isoDate?: string | null): string {
    return formatStaffUiDate(isoDate);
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

  settlementBadgeColor(status: SettlementStatus): UiBadgeColor {
    switch (status) {
      case 'PAID':
        return 'success';
      case 'APPROVED':
        return 'info';
      case 'VOIDED':
        return 'error';
      default:
        return 'warning';
    }
  }

  // ==================== Alta / Edición / Estado / Archivo Staff ====================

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
    this.staffDrawerDirty.set(false);
    this.staffDrawerOpen.set(true);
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
      next: () => {
        this.isSavingStaff.set(false);
        this.staffDrawerDirty.set(false);
        this.staffDrawerOpen.set(false);
        this.notificationService?.success(
          existingId ? 'Ficha del colaborador actualizada.' : 'Colaborador registrado.'
        );
        this.loadStaff();
      },
      error: () => this.isSavingStaff.set(false),
    });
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
          this.isLoadingCoverage.set(false);
        },
        error: () => this.isLoadingCoverage.set(false),
      });
  }

  // ==================== Evaluación y Pagos ====================

  loadCompensationContext(): void {
    this.loadSettlements();
    if (this.selectedEvalStaffId()) {
      this.runEvaluation();
      this.loadPoliciesForSelectedStaff();
    }
  }

  onEvalStaffChanged(staffId: string): void {
    this.selectedEvalStaffId.set(staffId);
    if (staffId) {
      this.runEvaluation();
      this.loadPoliciesForSelectedStaff();
      this.loadSettlements();
    } else {
      this.evaluationSnapshot.set(null);
      this.staffPolicies.set([]);
    }
  }

  loadPoliciesForSelectedStaff(): void {
    const staffId = this.selectedEvalStaffId();
    if (!staffId) return;
    this.compensationService.listPolicies(staffId).subscribe({
      next: (rows) => this.staffPolicies.set(rows ?? []),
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
          this.isLoadingSettlements.set(false);
        },
        error: () => this.isLoadingSettlements.set(false),
      });
  }

  openPolicyDrawer(): void {
    if (!this.selectedEvalStaffId()) return;
    const current = this.staffPolicies()[0];
    this.policyDisciplineId.set(current?.disciplineId ?? '');
    this.policyMode.set(current?.compensationMode ?? 'MANUAL_ONLY');
    this.policyPeriodUnit.set(current?.periodUnit ?? 'MONTHLY');
    this.policyRateAmount.set(current?.rateAmount ?? 0);
    this.policyEffectiveFrom.set(current?.effectiveFrom ?? toIsoDateLocal(new Date()));
    this.policyNotes.set(current?.notes ?? '');
    this.policyDrawerDirty.set(false);
    this.policyDrawerOpen.set(true);
  }

  savePolicy(): void {
    const staffId = this.selectedEvalStaffId();
    if (!staffId || this.isSavingPolicy()) return;
    const branchId = this.branchContextService.activeBranchId();
    this.isSavingPolicy.set(true);
    this.compensationService
      .upsertPolicy({
        branchId: branchId ?? null,
        staffMemberId: staffId,
        disciplineId: this.policyDisciplineId() || null,
        compensationMode: this.policyMode(),
        periodUnit: this.policyMode() === 'FIXED_PERIOD' ? this.policyPeriodUnit() : null,
        rateAmount: Math.max(0, Number(this.policyRateAmount()) || 0),
        effectiveFrom: this.policyEffectiveFrom() || null,
        notes: this.policyNotes().trim() || null,
      })
      .subscribe({
        next: () => {
          this.isSavingPolicy.set(false);
          this.policyDrawerDirty.set(false);
          this.policyDrawerOpen.set(false);
          this.notificationService?.success('Política de compensación guardada.');
          this.loadPoliciesForSelectedStaff();
          this.runEvaluation();
        },
        error: () => this.isSavingPolicy.set(false),
      });
  }

  openCreateSettlementDrawer(): void {
    if (!this.selectedEvalStaffId()) return;
    this.editingSettlementBatchId.set(null);
    this.settlementAdjustment.set(0);
    this.settlementNotes.set('');
    this.settlementDrawerDirty.set(false);
    this.settlementDrawerOpen.set(true);
  }

  openEditSettlementDrawer(batch: StaffSettlementBatchDto): void {
    this.editingSettlementBatchId.set(batch.id);
    this.settlementAdjustment.set(batch.manualAdjustment ?? 0);
    this.settlementNotes.set(batch.notes ?? '');
    this.settlementDrawerDirty.set(false);
    this.settlementDrawerOpen.set(true);
  }

  saveSettlementBatch(): void {
    const branchId = this.branchContextService.activeBranchId();
    const staffId = this.selectedEvalStaffId();
    const editingId = this.editingSettlementBatchId();
    if (this.isSavingSettlement()) return;
    if (!editingId && (!branchId || !staffId)) return;

    this.isSavingSettlement.set(true);
    const req$ = editingId
      ? this.compensationService.updateSettlementDraft(editingId, {
          manualAdjustment: Number(this.settlementAdjustment()) || 0,
          notes: this.settlementNotes().trim() || null,
        })
      : this.compensationService.createSettlementBatch({
          branchId: branchId!,
          staffMemberId: staffId,
          periodFrom: this.evalFrom(),
          periodTo: this.evalTo(),
          disciplineId: this.evalDisciplineId() || null,
          manualAdjustment: Number(this.settlementAdjustment()) || 0,
          notes: this.settlementNotes().trim() || null,
        });

    req$.subscribe({
      next: () => {
        this.isSavingSettlement.set(false);
        this.settlementDrawerDirty.set(false);
        this.settlementDrawerOpen.set(false);
        this.notificationService?.success(
          editingId ? 'Borrador de corte actualizado.' : 'Borrador de liquidación generado.'
        );
        this.loadSettlements();
      },
      error: () => this.isSavingSettlement.set(false),
    });
  }

  approveBatch(batch: StaffSettlementBatchDto): void {
    this.compensationService.approveSettlement(batch.id).subscribe({
      next: () => {
        this.notificationService?.success('Liquidación aprobada.');
        this.loadSettlements();
      },
    });
  }

  openCriticalBatchModal(batch: StaffSettlementBatchDto, action: CriticalBatchAction): void {
    this.pendingCriticalBatch.set(batch);
    this.pendingCriticalAction.set(action);
    this.criticalModalOpen.set(true);
  }

  confirmCriticalBatchAction(): void {
    const batch = this.pendingCriticalBatch();
    const action = this.pendingCriticalAction();
    if (!batch || !action || this.isSubmittingCritical()) return;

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
