import { CommonModule, DecimalPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal, effect } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { Observable } from 'rxjs';

import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { CatalogService } from '../../core/services/catalog.service';
import { FinanceService } from '../../core/services/finance.service';
import {
  CashShiftDto,
  CashShiftSummaryDto,
  ExpenseDto,
  ExpenseType,
  ServiceSessionOverviewDto,
  formatExpenseTypeLabel,
  formatShiftStatusLabel,
} from '../../core/models/finance.models';
import {
  ComboDto,
  DailyMenuDto,
  ServiceSessionMenuMode,
} from '../../core/models/catalog.models';
import { OrderDto } from '../../core/models/pos.models';
import { exportToCsv } from '../../shared/utils/csv-exporter';
import { ShiftDetailModalComponent } from './components/shift-detail-modal/shift-detail-modal.component';
import { ShiftSalesDetailViewComponent } from './components/shift-sales-detail-view/shift-sales-detail-view.component';

import {
  CardComponent,
  ButtonComponent,
  BadgeComponent,
  DrawerComponent,
  ModalComponent,
  FormFieldComponent,
  IconComponent,
  AuthorizationQueueComponent,
  ModuleContextChipsComponent,
  ModuleContextTab,
  OpenShiftDrawerComponent,
  ShiftStatusBadgeComponent,
} from '../../shared/components/ui';

type ShiftReviewAction = 'CONSOLIDATE' | 'RETURN' | 'REOPEN';

interface ShiftReview {
  action: ShiftReviewAction;
  shift: CashShiftDto;
}

const SHIFT_REVIEW_TEXTS = {
  CONSOLIDATE: {
    title: 'Consolidar turno',
    subtitle: 'El turno queda revisado y sus importes ya no cambian.',
    confirmLabel: 'Consolidar turno',
    noteLabel: 'Nota',
    optionalNote: true,
    done: 'Turno consolidado.',
  },
  RETURN: {
    title: 'Devolver turno al cajero',
    subtitle: 'El cajero verá el motivo y corregirá su conteo desde Mis Turnos.',
    confirmLabel: 'Devolver turno',
    noteLabel: 'Motivo',
    optionalNote: false,
    done: 'Turno devuelto al cajero.',
  },
  REOPEN: {
    title: 'Reabrir turno consolidado',
    subtitle: 'El turno vuelve a revisión. El motivo queda en su historial.',
    confirmLabel: 'Reabrir turno',
    noteLabel: 'Motivo',
    optionalNote: false,
    done: 'Turno reabierto: está otra vez en revisión.',
  },
};

@Component({
  selector: 'app-finance',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    DecimalPipe,
    DatePipe,
    CardComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    ModalComponent,
    FormFieldComponent,
    IconComponent,
    AuthorizationQueueComponent,
    OpenShiftDrawerComponent,
    ShiftStatusBadgeComponent,
    ModuleContextChipsComponent,
    ShiftDetailModalComponent,
    ShiftSalesDetailViewComponent,
  ],
  templateUrl: './finance.component.html',
})
export class FinanceComponent implements OnInit {
  readonly financeService = inject(FinanceService);
  readonly authService = inject(AuthService);
  readonly branchContextService = inject(BranchContextService);
  private readonly catalogService = inject(CatalogService, { optional: true });
  private readonly route = inject(ActivatedRoute, { optional: true });

  readonly currentBranchId = computed(() =>
    this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined
  );
  readonly branchTimezone = computed(
    () => this.branchContextService.activeBranch?.()?.timezone || 'America/La_Paz'
  );

  readonly activeTab = signal<'sessions' | 'shifts' | 'expenses' | 'authorizations'>('shifts');
  readonly contextTabs = computed<ModuleContextTab[]>(() => [
    {
      key: 'shifts',
      label: 'Turnos y Arqueos',
      icon: 'chart-square',
      badge: this.filteredShifts().length || null,
      testId: 'tab-shifts',
    },
    {
      key: 'sessions',
      label: 'Jornadas',
      icon: 'receipt-list',
      badge: this.activeServiceSession() ? 'Activa' : null,
      testId: 'tab-sessions',
    },
    {
      key: 'expenses',
      label: 'Gastos Caja Menor',
      icon: 'wallet-money',
      badge: this.financeService.pendingApprovalCount() || null,
      testId: 'tab-expenses',
    },
    {
      key: 'authorizations',
      label: 'Autorizaciones',
      icon: 'shield-user',
      badge: this.financeService.pendingAuthorizationCount() || null,
      testId: 'tab-authorizations',
    },
  ]);

  onContextTabChange(key: string): void {
    if (key === 'sessions' || key === 'shifts' || key === 'expenses' || key === 'authorizations') {
      this.activeTab.set(key);
    }
  }
  readonly expenseFilter = signal<string>('ALL');
  readonly isSubmitting = signal<boolean>(false);
  readonly feedbackMessage = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  // Vista a Pantalla Completa: Detalle Exhaustivo de Turno y Comandas (TASK-717)
  readonly selectedShiftForFullView = signal<string | null>(null);

  // Filtros de Auditoría de Turnos y Rango de Fechas
  readonly filterStartDate = signal<string>('');
  readonly filterEndDate = signal<string>('');
  readonly filterCashierId = signal<string>('ALL');
  readonly filterDiscrepancy = signal<string>('ALL'); // 'ALL' | 'CUADRADO' | 'SOBRANTE' | 'FALTANTE'
  readonly filterShiftStatus = signal<string>('ALL'); // 'ALL' o un ShiftStatus
  readonly shiftStatusFilters = [
    { value: 'ALL', label: 'Todos', testId: 'all' },
    { value: 'OPEN', label: 'Abiertos', testId: 'open' },
    { value: 'CLOSING', label: 'En cierre', testId: 'closing' },
    { value: 'IN_REVIEW', label: 'En revisión', testId: 'in-review' },
    { value: 'RETURNED', label: 'Devueltos', testId: 'returned' },
    { value: 'CONSOLIDATED', label: 'Consolidados', testId: 'consolidated' },
  ];
  readonly searchShiftQuery = signal<string>('');

  // Modal: Detalle Exhaustivo de Turno (Audit Drill-Down - TASK-508)
  readonly selectedShiftForDetail = signal<string | null>(null);
  readonly isDetailModalOpen = signal<boolean>(false);

  // Modal: Resumen de Turno Histórico y Comandas Asociadas
  readonly isSummaryModalOpen = signal<boolean>(false);
  readonly selectedHistoricalShift = signal<CashShiftDto | null>(null);
  readonly shiftSummaryData = signal<CashShiftSummaryDto | null>(null);
  readonly historicalOrders = signal<OrderDto[]>([]);
  readonly isLoadingOrders = signal<boolean>(false);

  // Modal: revisión de un turno
  readonly shiftReview = signal<ShiftReview | null>(null);
  readonly shiftReviewNote = signal<string>('');
  readonly shiftReviewNoteRequired = computed(() => {
    const review = this.shiftReview();
    return review !== null && (review.action !== 'CONSOLIDATE' || (review.shift.difference ?? 0) !== 0);
  });
  readonly shiftReviewText = computed(() => {
    const text = SHIFT_REVIEW_TEXTS[this.shiftReview()?.action ?? 'CONSOLIDATE'];
    const required = this.shiftReviewNoteRequired();
    return text.optionalNote
      ? { ...text, noteLabel: required ? 'Nota' : 'Nota (opcional)', hint: required ? 'El turno tiene diferencia: explica qué se decidió.' : '' }
      : { ...text, hint: '' };
  });

  // Modal: Abrir Turno
  readonly showOpenShiftModal = signal<boolean>(false);

  // Jornadas Operativas de Sucursal (TASK-812)
  readonly availableMenus = signal<DailyMenuDto[]>([]);
  readonly availableCombos = signal<ComboDto[]>([]);
  readonly suggestedMenuId = signal<string | null>(null);
  readonly expandedSessionId = signal<string | null>(null);
  readonly showOpenSessionModal = signal<boolean>(false);
  readonly sessionMenuModeInput = signal<ServiceSessionMenuMode>('DAILY_MENU');
  readonly selectedSessionMenuIds = signal<string[]>([]);
  readonly sessionNotesInput = signal<string>('');
  readonly consolidatedSessionOverview = signal<ServiceSessionOverviewDto | null>(null);

  readonly serviceSessions = computed<ServiceSessionOverviewDto[]>(() =>
    typeof this.financeService.serviceSessions === 'function' ? this.financeService.serviceSessions() : []
  );
  readonly activeServiceSession = computed<ServiceSessionOverviewDto | null>(() =>
    typeof this.financeService.activeServiceSession === 'function' ? this.financeService.activeServiceSession() : null
  );
  readonly selectableDailyMenus = computed<DailyMenuDto[]>(() =>
    this.availableMenus().filter((m) => m.isActive && !m.isFullCatalog)
  );
  readonly selectedSessionMenuOverlaps = computed<string[]>(() => {
    if (this.sessionMenuModeInput() !== 'DAILY_MENU') {
      return [];
    }
    const ids = this.selectedSessionMenuIds();
    if (ids.length <= 1) {
      return [];
    }
    const selectedMenus = ids
      .map((id) => this.availableMenus().find((m) => m.id === id))
      .filter((m): m is DailyMenuDto => Boolean(m));

    const dishOwners = new Map<string, string>();
    const comboOwners = new Map<string, string>();
    const conflicts: string[] = [];

    for (const menu of selectedMenus) {
      for (const item of menu.items || []) {
        const prev = dishOwners.get(item.dishId);
        if (prev) {
          conflicts.push(`Ítem "${item.dishName}" (${prev} y ${menu.name})`);
        } else {
          dishOwners.set(item.dishId, menu.name);
        }
      }
      for (const cid of menu.comboIds || []) {
        const prev = comboOwners.get(cid);
        if (prev) {
          const comboName = this.availableCombos().find((c) => c.id === cid)?.name || cid;
          conflicts.push(`Combo "${comboName}" (${prev} y ${menu.name})`);
        } else {
          comboOwners.set(cid, menu.name);
        }
      }
    }
    return conflicts;
  });

  constructor() {
    effect(() => {
      const branchId = this.currentBranchId();
      if (branchId) {
        this.refreshAll();
      }
    });
  }

  // Modal: Nuevo Gasto
  readonly showNewExpenseModal = signal<boolean>(false);
  readonly expenseDesc = signal<string>('');
  readonly expenseAmount = signal<number>(0);
  readonly expenseType = signal<ExpenseType>('DAILY_OPERATIONAL');
  readonly formatExpenseType = formatExpenseTypeLabel;
  readonly expensePaidDrawer = signal<boolean>(true);
  readonly expenseEvidence = signal<string>('');
  readonly expenseDate = signal<string>(new Date().toISOString().substring(0, 10));

  // Permisos de usuario
  readonly canApprove = computed(() => {
    const role = this.authService.currentUser()?.role || '';
    return ['ADMIN_TENANT', 'BRANCH_MANAGER'].includes(role);
  });

  // Turnos históricos filtrados reactivamente
  readonly filteredShifts = computed<CashShiftDto[]>(() => {
    let list = this.financeService.shifts();
    const status = this.filterShiftStatus();
    if (status !== 'ALL') {
      list = list.filter((s) => s.status === status);
    }

    const query = this.searchShiftQuery().trim().toLowerCase();
    if (query) {
      list = list.filter(
        (s) =>
          s.openedByName?.toLowerCase().includes(query) ||
          s.id.toLowerCase().includes(query)
      );
    }

    return list;
  });

  // KPIs Históricos / Auditoría
  readonly totalAuditedSales = computed<number>(() => {
    return this.financeService
      .shifts()
      .reduce(
        (sum, s) =>
          sum + (s.totalCashSales || 0) + (s.totalCardSales || 0) + (s.totalOtherSales || 0),
        0
      );
  });

  readonly totalAuditedDiscrepancy = computed<number>(() => {
    return this.financeService
      .shifts()
      .filter((s) => s.difference != null)
      .reduce((sum, s) => sum + (s.difference || 0), 0);
  });

  // Cajeros únicos disponibles según los turnos registrados
  readonly availableCashiers = computed<{ id: string; name: string }[]>(() => {
    const shifts = this.financeService.shifts();
    const map = new Map<string, string>();
    for (const s of shifts) {
      if (s.openedBy) {
        map.set(s.openedBy, s.openedByName || `Cajero (${s.openedBy.substring(0, 8)})`);
      }
    }
    return Array.from(map.entries()).map(([id, name]) => ({ id, name }));
  });

  // Gastos filtrados
  readonly filteredExpenses = computed(() => {
    const list = this.financeService.expenses();
    const filter = this.expenseFilter();
    if (filter === 'ALL') {
      return list;
    }
    return list.filter((e) => e.approvalStatus === filter);
  });

  ngOnInit(): void {
    this.route?.queryParamMap?.subscribe((params) => {
      const tab = params.get('tab');
      if (tab === 'sessions' || tab === 'shifts' || tab === 'expenses' || tab === 'authorizations') {
        this.activeTab.set(tab);
      }
    });
    this.refreshAll();
  }

  refreshAll(): void {
    const branchId = this.currentBranchId();
    this.financeService.loadCurrentShift(branchId).subscribe();
    this.applyShiftFilters();
    this.financeService.loadExpenses(branchId).subscribe();
    this.financeService.loadAuthorizations(branchId).subscribe();
    if (typeof this.financeService.loadServiceSessions === 'function') {
      this.financeService.loadServiceSessions(branchId).subscribe();
    }
    if (this.catalogService && typeof this.catalogService.getDailyMenus === 'function') {
      this.catalogService.getDailyMenus(branchId, false).subscribe({
        next: (menus) => this.availableMenus.set(menus || []),
        error: () => this.availableMenus.set([]),
      });
    }
    if (this.catalogService && typeof this.catalogService.getSuggestedMenu === 'function') {
      this.catalogService.getSuggestedMenu(branchId).subscribe({
        next: (res) => this.suggestedMenuId.set(res?.suggestedMenu?.id ?? null),
        error: () => this.suggestedMenuId.set(null),
      });
    }
    if (this.catalogService && typeof this.catalogService.getCombos === 'function') {
      this.catalogService.getCombos(branchId).subscribe({
        next: (combos) => this.availableCombos.set(combos || []),
        error: () => this.availableCombos.set([]),
      });
    }
  }

  // --- Filtros y Auditoría Multicriterio de Turnos (TASK-508) ---

  applyShiftFilters(): void {
    const branchId = this.currentBranchId();
    this.financeService
      .loadShiftsHistory({
        branchId,
        startDate: this.filterStartDate() || undefined,
        endDate: this.filterEndDate() || undefined,
        cashierId: this.filterCashierId() !== 'ALL' ? this.filterCashierId() : undefined,
        status: this.filterShiftStatus() !== 'ALL' ? this.filterShiftStatus() : undefined,
        discrepancyType: this.filterDiscrepancy() !== 'ALL' ? this.filterDiscrepancy() : undefined,
        limit: 100,
      })
      .subscribe();
  }

  setPresetDateRange(preset: 'today' | 'yesterday' | 'last7days' | 'thisMonth'): void {
    const now = new Date();
    const formatDate = (d: Date) => {
      const year = d.getFullYear();
      const month = String(d.getMonth() + 1).padStart(2, '0');
      const day = String(d.getDate()).padStart(2, '0');
      return `${year}-${month}-${day}`;
    };

    const todayStr = formatDate(now);

    if (preset === 'today') {
      this.filterStartDate.set(todayStr);
      this.filterEndDate.set(todayStr);
    } else if (preset === 'yesterday') {
      const y = new Date(now);
      y.setDate(y.getDate() - 1);
      const yStr = formatDate(y);
      this.filterStartDate.set(yStr);
      this.filterEndDate.set(yStr);
    } else if (preset === 'last7days') {
      const past = new Date(now);
      past.setDate(past.getDate() - 6);
      this.filterStartDate.set(formatDate(past));
      this.filterEndDate.set(todayStr);
    } else if (preset === 'thisMonth') {
      const firstDay = new Date(now.getFullYear(), now.getMonth(), 1);
      this.filterStartDate.set(formatDate(firstDay));
      this.filterEndDate.set(todayStr);
    }

    this.applyShiftFilters();
  }

  clearShiftFilters(): void {
    this.filterStartDate.set('');
    this.filterEndDate.set('');
    this.filterCashierId.set('ALL');
    this.filterDiscrepancy.set('ALL');
    this.filterShiftStatus.set('ALL');
    this.searchShiftQuery.set('');
    this.applyShiftFilters();
  }

  openShiftDetail(shiftId: string): void {
    this.selectedShiftForDetail.set(shiftId);
    this.isDetailModalOpen.set(true);
    this.openFullShiftDetail(shiftId);
  }

  openFullShiftDetail(shiftId: string): void {
    this.selectedShiftForFullView.set(shiftId);
  }

  closeFullShiftDetail(): void {
    this.selectedShiftForFullView.set(null);
  }

  closeShiftDetail(): void {
    this.isDetailModalOpen.set(false);
    this.selectedShiftForDetail.set(null);
  }

  exportShiftsListCsv(): void {
    const shifts = this.filteredShifts();
    const headers = [
      'ID Turno',
      'Cajero',
      'Apertura',
      'Cierre',
      'Base Inicial (Bs.)',
      'Ventas Efectivo (Bs.)',
      'Ventas Tarjeta (Bs.)',
      'Otras Ventas (Bs.)',
      'Gastos Gaveta (Bs.)',
      'Reintegros Efectivo (Bs.)',
      'Efectivo Esperado (Bs.)',
      'Efectivo Real (Bs.)',
      'Diferencia (Bs.)',
      'Estado',
    ];

    const rows = shifts.map((s) => [
      s.id,
      s.openedByName || 'Cajero',
      s.openedAt || '',
      s.closedAt || 'EN CURSO',
      (s.initialCash ?? 0).toFixed(2),
      (s.totalCashSales ?? 0).toFixed(2),
      (s.totalCardSales ?? 0).toFixed(2),
      (s.totalOtherSales ?? 0).toFixed(2),
      (s.totalCashExpenses ?? 0).toFixed(2),
      (s.totalCashRefunds ?? 0).toFixed(2),
      s.expectedCash != null ? Number(s.expectedCash).toFixed(2) : 'N/A',
      s.actualCash != null ? Number(s.actualCash).toFixed(2) : 'N/A',
      s.difference != null ? Number(s.difference).toFixed(2) : 'N/A',
      formatShiftStatusLabel(s.status),
    ]);

    const today = new Date().toISOString().substring(0, 10);
    exportToCsv(`historico_turnos_${today}.csv`, headers, rows);
  }

  // --- Modal: Resumen de Turno de Auditoría y Comandas ---

  viewShiftSummary(shift: CashShiftDto): void {
    this.selectedHistoricalShift.set(shift);
    this.shiftSummaryData.set(null);
    this.historicalOrders.set([]);
    this.isSummaryModalOpen.set(true);

    this.financeService.getShiftSummary(shift.id).subscribe({
      next: (data) => this.shiftSummaryData.set(data),
      error: () => this.shiftSummaryData.set(null),
    });

    this.isLoadingOrders.set(true);
    this.financeService.loadShiftOrders(shift.id).subscribe({
      next: (orders) => {
        this.historicalOrders.set(orders || []);
        this.isLoadingOrders.set(false);
      },
      error: () => {
        this.historicalOrders.set([]);
        this.isLoadingOrders.set(false);
      },
    });
  }

  closeShiftSummaryModal(): void {
    this.isSummaryModalOpen.set(false);
    this.selectedHistoricalShift.set(null);
    this.shiftSummaryData.set(null);
    this.historicalOrders.set([]);
  }

  // --- Consolidación y Reapertura de Turnos ---

  openShiftReview(action: ShiftReviewAction, shift: CashShiftDto): void {
    this.shiftReviewNote.set('');
    this.shiftReview.set({ action, shift });
  }

  closeShiftReview(): void {
    this.shiftReview.set(null);
  }

  confirmShiftReview(): void {
    const review = this.shiftReview();
    const note = this.shiftReviewNote().trim();
    if (!review || (this.shiftReviewNoteRequired() && !note)) return;

    this.isSubmitting.set(true);
    this.requestShiftReview(review, note).subscribe({
      next: () => {
        this.isSubmitting.set(false);
        this.closeShiftReview();
        this.feedbackMessage.set({ type: 'success', text: SHIFT_REVIEW_TEXTS[review.action].done });
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmitting.set(false);
        const msg = err.error?.detail || err.error?.message || 'No se pudo guardar la revisión del turno.';
        this.feedbackMessage.set({ type: 'error', text: msg });
      },
    });
  }

  private requestShiftReview({ action, shift }: ShiftReview, note: string): Observable<CashShiftDto> {
    switch (action) {
      case 'RETURN':
        return this.financeService.returnShift(shift.id, note);
      case 'REOPEN':
        return this.financeService.reopenShift(shift.id, note);
      default:
        return this.financeService.consolidateShift(shift.id, note);
    }
  }

  // --- Acciones de Turno ---

  private closeAllDrawers(): void {
    this.showOpenShiftModal.set(false);
    this.showNewExpenseModal.set(false);
    this.showOpenSessionModal.set(false);
    this.consolidatedSessionOverview.set(null);
  }

  openOpenShiftModal(): void {
    this.closeAllDrawers();
    this.feedbackMessage.set(null);
    this.showOpenShiftModal.set(true);
  }

  closeOpenShiftModal(): void {
    this.showOpenShiftModal.set(false);
  }

  confirmOpenShift(initialCash: number): void {
    const branchId = this.authService.currentUser()?.branchId;
    if (!branchId) {
      this.feedbackMessage.set({ type: 'error', text: 'No hay una sucursal activa asignada.' });
      return;
    }

    this.isSubmitting.set(true);
    this.financeService.openShift({ branchId, initialCash }).subscribe({
      next: () => {
        this.isSubmitting.set(false);
        this.showOpenShiftModal.set(false);
        this.feedbackMessage.set({ type: 'success', text: 'Turno de caja abierto exitosamente.' });
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmitting.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al abrir el turno.';
        this.feedbackMessage.set({ type: 'error', text: msg });
      },
    });
  }

  // --- Acciones de Gastos ---

  openNewExpenseModal(): void {
    this.closeAllDrawers();
    this.expenseDesc.set('');
    this.expenseAmount.set(0);
    this.expenseType.set('DAILY_OPERATIONAL');
    this.expensePaidDrawer.set(true);
    this.expenseEvidence.set('');
    this.expenseDate.set(new Date().toISOString().substring(0, 10));
    this.feedbackMessage.set(null);
    this.showNewExpenseModal.set(true);
  }

  closeNewExpenseModal(): void {
    this.showNewExpenseModal.set(false);
  }

  confirmNewExpense(): void {
    const branchId = this.authService.currentUser()?.branchId;
    if (!branchId) return;

    if (!this.expenseDesc().trim() || this.expenseAmount() <= 0) {
      this.feedbackMessage.set({
        type: 'error',
        text: 'Complete los campos obligatorios del gasto.',
      });
      return;
    }

    this.isSubmitting.set(true);
    this.financeService
      .createExpense({
        branchId,
        cashShiftId: this.financeService.currentShift()?.id,
        expenseType: this.expenseType(),
        description: this.expenseDesc().trim(),
        amount: this.expenseAmount(),
        paidFromCashDrawer: this.expensePaidDrawer(),
        evidenceUrl: this.expenseEvidence().trim() || undefined,
        expenseDate: this.expenseDate(),
      })
      .subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.showNewExpenseModal.set(false);
          this.feedbackMessage.set({ type: 'success', text: 'Gasto registrado correctamente.' });
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmitting.set(false);
          const msg = err.error?.detail || err.error?.message || 'Error al registrar el gasto.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
  }

  approveExpense(expense: ExpenseDto): void {
    this.isSubmitting.set(true);
    this.financeService
      .approveExpense(expense.id, {
        status: 'APPROVED',
        approvalNotes: 'Aprobado por administración de sucursal',
      })
      .subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.feedbackMessage.set({
            type: 'success',
            text: `Gasto "${expense.description}" aprobado.`,
          });
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmitting.set(false);
          const msg = err.error?.detail || 'Error al aprobar el gasto.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
  }

  rejectExpense(expense: ExpenseDto): void {
    this.isSubmitting.set(true);
    this.financeService
      .approveExpense(expense.id, {
        status: 'REJECTED',
        approvalNotes: 'Gasto rechazado en revisión administrativa',
      })
      .subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.feedbackMessage.set({
            type: 'success',
            text: `Gasto "${expense.description}" rechazado.`,
          });
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmitting.set(false);
          const msg = err.error?.detail || 'Error al rechazar el gasto.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
  }

  // --- Autorizaciones de Turno Remotas (ADR-0019) ---

  onApproveAuthorization(event: { id: string; notes?: string; refundSource?: string }): void {
    this.isSubmitting.set(true);
    this.financeService.approveAuthorization(event.id, event.notes, event.refundSource).subscribe({
      next: () => {
        this.isSubmitting.set(false);
        this.feedbackMessage.set({
          type: 'success',
          text: 'Solicitud de autorización aprobada exitosamente.',
        });
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmitting.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al aprobar la solicitud.';
        this.feedbackMessage.set({ type: 'error', text: msg });
      },
    });
  }

  onRejectAuthorization(event: { id: string; reason: string }): void {
    this.isSubmitting.set(true);
    this.financeService.rejectAuthorization(event.id, event.reason).subscribe({
      next: () => {
        this.isSubmitting.set(false);
        this.feedbackMessage.set({
          type: 'success',
          text: 'Solicitud de autorización rechazada.',
        });
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmitting.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al rechazar la solicitud.';
        this.feedbackMessage.set({ type: 'error', text: msg });
      },
    });
  }

  // --- Jornadas Operativas de Sucursal y Consolidación (TASK-812) ---

  toggleExpandedSession(sessionId: string): void {
    this.expandedSessionId.update((curr) => (curr === sessionId ? null : sessionId));
  }

  openOpenSessionModal(): void {
    this.closeAllDrawers();
    const active = this.activeServiceSession();
    const customMenus = this.selectableDailyMenus();
    if (active) {
      const mode: ServiceSessionMenuMode =
        active.session.menuMode === 'FULL_CATALOG' ? 'FULL_CATALOG' : 'DAILY_MENU';
      this.sessionMenuModeInput.set(mode);
      const ids =
        active.session.menuIds && active.session.menuIds.length > 0
          ? active.session.menuIds
          : active.session.dailyMenuId
            ? [active.session.dailyMenuId]
            : [];
      this.selectedSessionMenuIds.set(mode === 'DAILY_MENU' ? ids : []);
      this.sessionNotesInput.set(active.session.notes || '');
    } else {
      const suggested =
        this.suggestedMenuId() ||
        customMenus.find((m) => m.isDefaultForToday)?.id ||
        customMenus[0]?.id ||
        null;
      this.sessionMenuModeInput.set(suggested ? 'DAILY_MENU' : 'FULL_CATALOG');
      this.selectedSessionMenuIds.set(suggested ? [suggested] : []);
      this.sessionNotesInput.set('');
    }
    this.showOpenSessionModal.set(true);
  }

  closeOpenSessionModal(): void {
    this.showOpenSessionModal.set(false);
  }

  toggleSessionMenuSelection(menuId: string): void {
    this.selectedSessionMenuIds.update((list) =>
      list.includes(menuId) ? list.filter((id) => id !== menuId) : [...list, menuId]
    );
  }

  isSessionMenuSelected(menuId: string): boolean {
    return this.selectedSessionMenuIds().includes(menuId);
  }

  confirmOpenServiceSession(): void {
    const branchId = this.currentBranchId();
    if (!branchId) return;
    const mode = this.sessionMenuModeInput();
    const menuIds = this.selectedSessionMenuIds();

    if (mode === 'DAILY_MENU' && menuIds.length === 0) {
      this.feedbackMessage.set({
        type: 'error',
        text: 'Selecciona al menos una lista de ventas compatible para abrir la Jornada.',
      });
      return;
    }
    if (this.selectedSessionMenuOverlaps().length > 0) {
      this.feedbackMessage.set({
        type: 'error',
        text: `Lista de ventas incompatible: ${this.selectedSessionMenuOverlaps().join(', ')}`,
      });
      return;
    }

    this.isSubmitting.set(true);
    this.financeService
      .openServiceSession({
        branchId,
        menuMode: mode,
        dailyMenuId: mode === 'DAILY_MENU' ? menuIds[0] : null,
        menuIds: mode === 'DAILY_MENU' ? menuIds : [],
        notes: this.sessionNotesInput().trim() || null,
      })
      .subscribe({
        next: (overview) => {
          this.isSubmitting.set(false);
          this.showOpenSessionModal.set(false);
          const names = overview.session.menuNames?.join(' + ') || overview.session.dailyMenuName || 'Catálogo Completo';
          this.feedbackMessage.set({
            type: 'success',
            text: `Jornada configurada exitosamente (${names}).`,
          });
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmitting.set(false);
          const msg = err?.problemDetail?.detail || err?.error?.detail || err?.error?.message || 'No se pudo abrir la Jornada.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
  }

  closeAndConsolidateSession(overview: ServiceSessionOverviewDto): void {
    if (overview.openShiftsCount > 0) {
      this.feedbackMessage.set({
        type: 'error',
        text: 'No se puede cerrar la jornada mientras existan turnos de caja abiertos.',
      });
      return;
    }

    this.isSubmitting.set(true);
    this.financeService.closeServiceSession(overview.session.id).subscribe({
      next: (closedOverview) => {
        this.isSubmitting.set(false);
        this.closeAllDrawers();
        this.consolidatedSessionOverview.set(closedOverview);
        this.feedbackMessage.set({
          type: 'success',
          text: 'Jornada cerrada y consolidada correctamente.',
        });
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmitting.set(false);
        const msg = err?.problemDetail?.detail || err?.error?.detail || err?.error?.message || 'No se pudo cerrar la Jornada.';
        this.feedbackMessage.set({ type: 'error', text: msg });
      },
    });
  }

  openSessionConsolidationModal(overview: ServiceSessionOverviewDto): void {
    this.closeAllDrawers();
    this.consolidatedSessionOverview.set(overview);
  }

  closeSessionConsolidationModal(): void {
    this.consolidatedSessionOverview.set(null);
  }

  getPaymentBreakdown(source: {
    totalCashSales?: number;
    totalCardSales?: number;
    totalOtherSales?: number;
    salesByPaymentMethod?: Record<string, number>;
  } | null | undefined): { CASH: number; QR: number; CARD: number; TRANSFER: number } {
    if (!source) {
      return { CASH: 0, QR: 0, CARD: 0, TRANSFER: 0 };
    }
    const map = source.salesByPaymentMethod;
    if (map && Object.keys(map).length > 0) {
      return {
        CASH: Number(map['CASH'] ?? source.totalCashSales ?? 0),
        QR: Number(map['QR'] ?? 0),
        CARD: Number(map['CARD'] ?? source.totalCardSales ?? 0),
        TRANSFER: Number(map['TRANSFER'] ?? 0),
      };
    }
    return {
      CASH: Number(source.totalCashSales ?? 0),
      QR: Number(source.totalOtherSales ?? 0),
      CARD: Number(source.totalCardSales ?? 0),
      TRANSFER: 0,
    };
  }
}
