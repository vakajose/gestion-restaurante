import { CommonModule, DecimalPipe, DatePipe } from '@angular/common';
import { Component, OnInit, OnDestroy, computed, inject, signal, DestroyRef, effect, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { interval, Observable, Subscription, catchError, concatMap, firstValueFrom, from, map, of, switchMap, throwError, toArray } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { FinanceService } from '../../core/services/finance.service';
import { CounterService } from '../../core/services/counter.service';
import { CounterCountLineDto, CounterEntry, toCounterEntries, toCounterRequest } from '../../core/models/counter.models';
import { PosService } from '../../core/services/pos.service';
import { NotificationService } from '../../core/services/notification.service';
import { PlatformBrandingService } from '../../core/services/platform-branding.service';
import { CompanyService } from '../../core/services/company.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import {
  ReportPrintService,
  FALLBACK_POS_RECEIPT_TEMPLATE,
  FALLBACK_SHIFT_SUMMARY_TEMPLATE,
} from '../../core/reporting/report-print.service';
import { ReportingService } from '../../core/reporting/reporting.service';
import { ReportTemplate, formatCompactReceiptTemplateLabel } from '../../core/reporting/reporting.models';
import {
  CashShiftDto,
  ShiftAuthorizationDto,
  ShiftCountDraft,
  formatShiftStatusLabel,
  OpenShiftChoice,
  ShiftCounterOptions,
  batchApproval,
} from '../../core/models/finance.models';
import {
  OrderDto,
  CancelOrderRequest,
  CancellationPolicyType,
  cancellationReasonLabel,
} from '../../core/models/pos.models';
import { CancelSaleDrawerComponent, CancellationDraft } from './components/cancel-sale-drawer.component';

import {
  CardComponent,
  ButtonComponent,
  BadgeComponent,
  ModalComponent,
  IconComponent,
  AuthorizationQueueComponent,
  ColumnPickerComponent,
  ModuleContextChipsComponent,
  ModuleContextExtension,
  ModuleContextTab,
  OpenShiftDrawerComponent,
  PageWrapperComponent,
  TableColumnDef,
  loadPersistedColumns,
  savePersistedColumns,
  ShiftStatusBadgeComponent,
  StackedCellDirective,
  StackedRowsDirective,
} from '../../shared/components/ui';
import { todayInTimezone } from '../../shared/utils/business-date.utils';
import { AuthorizePinDrawerComponent } from './components/authorize-pin-drawer.component';
import { AuthorizeAllPinDrawerComponent } from './components/authorize-all-pin-drawer.component';
import { ExpenseDraft, ExpenseFormDrawerComponent } from './components/expense-form-drawer.component';
import { MyShiftsComponent } from './components/my-shifts.component';
import { ShiftClosingComponent, ShiftClosingStep, closingStages } from './components/shift-closing.component';
import { CounterTabComponent } from './components/counter-tab.component';
import { ExtractionDraft, NewRequestDrawerComponent } from './components/new-request-drawer.component';
import { ShiftReviewComponent } from '../finance/components/shift-review/shift-review.component';

type CashControlTab = 'orders' | 'counter' | 'authorizations' | 'my-shifts';

/** Solo un panel lateral puede estar abierto a la vez. */
type CashControlPanel =
  | { kind: 'open-shift' }
  | { kind: 'expense' }
  | { kind: 'new-request' }
  | { kind: 'authorize'; authorization: ShiftAuthorizationDto }
  | { kind: 'authorize-all'; authorizations: ShiftAuthorizationDto[] }
  | { kind: 'cancel-sale'; order: OrderDto };

@Component({
  selector: 'app-cash-control',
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
    ModalComponent,
    IconComponent,
    AuthorizationQueueComponent,
    ColumnPickerComponent,
    ModuleContextChipsComponent,
    OpenShiftDrawerComponent,
    PageWrapperComponent,
    StackedCellDirective,
    StackedRowsDirective,
    AuthorizePinDrawerComponent,
    AuthorizeAllPinDrawerComponent,
    ExpenseFormDrawerComponent,
    CancelSaleDrawerComponent,
    MyShiftsComponent,
    ShiftClosingComponent,
    CounterTabComponent,
    NewRequestDrawerComponent,
    ShiftStatusBadgeComponent,
    ShiftReviewComponent,
  ],
  templateUrl: './cash-control.component.html',
})
export class CashControlComponent implements OnInit, OnDestroy {
  readonly financeService = inject(FinanceService);
  private readonly counterService = inject(CounterService);
  readonly posService = inject(PosService);
  readonly authService = inject(AuthService);
  readonly branchContextService = inject(BranchContextService);
  readonly notifService = inject(NotificationService);
  readonly reportPrintService = inject(ReportPrintService);
  readonly verticalProfileService = inject(VerticalProfileService);
  readonly cancellationPolicy = this.verticalProfileService.defaultCancellationPolicy;
  readonly reportingService = inject(ReportingService, { optional: true });
  readonly platformBrandingService = inject(PlatformBrandingService, { optional: true });
  readonly companyService = inject(CompanyService, { optional: true });
  private readonly destroyRef = inject(DestroyRef);

  // Plantillas de Impresión y Reimpresión (PB-075 / TASK-716)
  readonly availableReceiptTemplates = signal<ReportTemplate[]>([]);
  readonly selectedReceiptTemplateId = signal<string>('');
  readonly isPrintingReceipt = signal<boolean>(false);

  readonly selectedReceiptTemplateTitle = computed(() => {
    const id = this.selectedReceiptTemplateId();
    const match = this.availableReceiptTemplates().find((t) => t.id === id);
    return match ? `${match.name} (${match.paperFormat})` : 'Seleccionar Plantilla de Impresión';
  });

  getCompactReceiptTemplateLabel(tpl: ReportTemplate): string {
    return formatCompactReceiptTemplateLabel(tpl, this.availableReceiptTemplates());
  }

  readonly currentBranchId = computed(() =>
    this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined
  );

  // Navegación de pestañas (proyectada al Topbar Contextual)
  readonly activeTab = signal<CashControlTab>('orders');
  readonly contextTabs = computed<ModuleContextTab[]>(() => [
    {
      key: 'orders',
      label: 'Ventas y Pedidos',
      icon: 'receipt-list',
      badge: this.filteredOrders().length || null,
      testId: 'tab-orders',
    },
    // Solo cuando el turno en pantalla cuadra mostrador (especificación §4.1).
    ...(this.activeShift()?.counter
      ? [
          {
            key: 'counter',
            label: 'Mostrador',
            icon: 'box-minimalistic',
            badge: this.counterUnverified() ? 1 : null,
            testId: 'tab-counter',
          } satisfies ModuleContextTab,
        ]
      : []),
    {
      key: 'authorizations',
      label: 'Autorizaciones',
      icon: 'shield-user',
      badge: this.financeService.pendingAuthorizationCount() || null,
      testId: 'tab-authorizations',
    },
    {
      key: 'my-shifts',
      label: 'Mis Turnos',
      icon: 'clock',
      testId: 'tab-my-shifts',
    },
  ]);

  onContextTabChange(key: string): void {
    if (this.contextTabs().some((tab) => tab.key === key)) {
      this.panel.set(null);
      this.reviewingShiftId.set(null);
      this.activeTab.set(key as CashControlTab);
    }
  }

  // Selector dinámico de columnas visibles (Design System v3.2)
  readonly hasServiceModalities = computed<boolean>(
    () => this.verticalProfileService.capabilities().hasServiceModalities
  );
  readonly orderColumnDefs = computed<TableColumnDef[]>(() => [
    { key: 'time', label: 'Hora', defaultVisible: true },
    { key: 'ticket', label: 'Ticket #', locked: true },
    { key: 'modality', label: 'Modalidad', defaultVisible: this.hasServiceModalities() },
    { key: 'customer', label: 'Cliente', defaultVisible: true },
    { key: 'cashier', label: 'Cajero', defaultVisible: true },
    { key: 'payment', label: 'Método de Pago', defaultVisible: true },
    { key: 'items', label: 'Ítems', defaultVisible: true },
    { key: 'total', label: 'Total', locked: true },
    { key: 'actions', label: 'Acciones', locked: true },
  ]);
  private readonly ordersColsStorageKey = computed<string>(
    () => `tecton_table_cols:cash-control-orders:${this.authService.currentUser()?.id || 'anon'}`
  );
  readonly visibleOrderColumns = signal<Set<string>>(
    new Set(['time', 'ticket', 'customer', 'cashier', 'payment', 'items', 'total', 'actions'])
  );
  private readonly syncOrderColsEffect = effect(() => {
    const key = this.ordersColsStorageKey();
    const defs = this.orderColumnDefs();
    untracked(() => {
      this.visibleOrderColumns.set(loadPersistedColumns(key, defs));
    });
  });

  isOrderColVisible(key: string): boolean {
    const col = this.orderColumnDefs().find((c) => c.key === key);
    if (col?.locked) return true;
    return this.visibleOrderColumns().has(key);
  }

  onVisibleOrderColumnsChange(next: Set<string>): void {
    this.visibleOrderColumns.set(next);
    savePersistedColumns(this.ordersColsStorageKey(), next);
  }

  // Turno seleccionado (para multi-cajero)
  readonly selectedShiftId = signal<string | null>(null);

  // Filtros de Comandas
  readonly filterCashier = signal<string>('ALL'); // 'ALL' | 'MINE' | cashierId
  readonly filterPaymentMethod = signal<string>('ALL'); // 'ALL' | 'CASH' | 'CARD' | 'QR' | 'TRANSFER'
  readonly filterOrderType = signal<string>('ALL'); // 'ALL' | 'DINE_IN' | 'TAKEOUT' | 'SCHEDULED_PICKUP' | 'DELIVERY'
  readonly searchQuery = signal<string>('');

  // Filtros de Gastos

  // Modal: Detalle de Comanda
  readonly isDetailModalOpen = signal<boolean>(false);
  readonly selectedOrder = signal<OrderDto | null>(null);

  // Estados de Formulario / Acciones
  readonly isSubmitting = signal<boolean>(false);

  // Panel lateral activo (apertura, gasto, autorización con PIN o detalle de turno)
  readonly panel = signal<CashControlPanel | null>(null);
  readonly shiftCounters = signal<ShiftCounterOptions | null>(null);
  readonly authorizationToApprove = computed(() => {
    const panel = this.panel();
    return panel?.kind === 'authorize' ? panel.authorization : null;
  });
  readonly authorizationsToApprove = computed(() => {
    const panel = this.panel();
    return panel?.kind === 'authorize-all' ? panel.authorizations : null;
  });
  readonly batch = computed(() => batchApproval(this.financeService.authorizations()));

  // Revisión de un turno propio (subnivel de Mis Turnos)
  readonly reviewingShiftId = signal<string | null>(null);
  private readonly reviewedShift = signal<CashShiftDto | null>(null);
  readonly reviewExtension = computed<ModuleContextExtension | null>(() => {
    if (!this.reviewingShiftId()) return null;
    const shift = this.reviewedShift();
    return {
      backLabel: 'Volver a Mis Turnos',
      label: shift ? `Turno del ${new Date(shift.openedAt).toLocaleDateString('es-BO', { day: '2-digit', month: '2-digit' })}` : 'Turno',
      badge: shift ? formatShiftStatusLabel(shift.status) : null,
    };
  });

  // Cierre de turno (subnivel del módulo): turno que se cuenta, avance y paso
  readonly closingShift = signal<CashShiftDto | null>(null);
  readonly closingDraft = signal<ShiftCountDraft>({ actualCash: null, notes: '' });
  readonly closingStep = signal<ShiftClosingStep>(1);
  readonly closingCounterEntries = signal<CounterEntry[]>([]);
  readonly closingCounterResult = signal<CounterCountLineDto[]>([]);
  readonly closingExtension = computed<ModuleContextExtension | null>(() => {
    const shift = this.closingShift();
    if (!shift) return null;
    return {
      backLabel: this.activeTab() === 'my-shifts' ? 'Volver a Mis Turnos' : 'Volver a Caja',
      label: this.activeTab() === 'my-shifts' ? 'Corregir conteo' : 'Cierre de turno',
      badge: shift.status === 'IN_REVIEW' ? null : `Paso ${this.closingStep()} de ${closingStages(shift).length}`,
    };
  });
  readonly closingCancelMode = computed<'none' | 'direct' | 'with-reason'>(() => {
    if (this.closingShift()?.closedBy === this.currentUser()?.id) return 'direct';
    return this.supervisesShifts() ? 'with-reason' : 'none';
  });

  /** Solicitudes que impiden cerrar el turno en pantalla (el backend aplica la misma regla). */
  readonly pendingShiftAuthorizations = computed(() => {
    const shiftId = this.activeShift()?.id;
    return this.financeService.authorizations().filter((a) => a.status === 'PENDING' && a.cashShiftId === shiftId);
  });

  /** El administrador registra gastos ya aprobados; el resto necesita autorización. */
  readonly expenseNeedsAuthorization = computed(
    () => !['ADMIN_TENANT', 'SUPERADMIN'].includes(this.currentUser()?.role || '')
  );

  // Anulación de venta (ADR-0019 / TASK-1128)
  readonly orderToCancel = computed(() => {
    const panel = this.panel();
    return panel?.kind === 'cancel-sale' ? panel.order : null;
  });
  /** Anulación que un supervisor ya aprobó: puede ejecutarse sin volver a pedir autorización. */
  readonly approvedCancellation = computed(() => {
    const orderId = this.orderToCancel()?.id;
    if (!orderId) return null;
    return (
      this.financeService
        .authorizations()
        .find((a) => a.requestType === 'ORDER_CANCELLATION' && a.status === 'APPROVED' && a.referenceId === orderId) ?? null
    );
  });
  readonly selfAuthorizesCancellation = signal<boolean>(false);
  readonly isSubmittingCancel = signal<boolean>(false);

  private autoRefreshSub?: Subscription;

  // Permisos y Usuario
  readonly currentUser = computed(() => this.authService.currentUser());


  readonly supervisesShifts = computed<boolean>(() => this.authService.hasPermission('finance:shifts_supervisor'));

  // Turno Activo Efectivo (prioriza el seleccionado o el currentShift del usuario)
  readonly activeShift = computed<CashShiftDto | null>(() => {
    const selId = this.selectedShiftId();
    if (selId) {
      const found = this.financeService.activeShifts().find((s) => s.id === selId);
      if (found) return found;
    }
    return this.financeService.currentShift();
  });

  readonly hasActiveShift = computed<boolean>(() => {
    const shift = this.activeShift();
    return Boolean(shift && shift.status === 'OPEN');
  });
  readonly isClosing = computed<boolean>(() => this.activeShift()?.status === 'CLOSING');
  readonly counterUnverified = computed<boolean>(() => {
    const shift = this.activeShift();
    return shift?.status === 'OPEN' && !!shift.counter && !shift.counter.verified;
  });
  /** Abierto o en cierre: todavía ocupa la caja. */
  readonly hasShiftInCourse = computed<boolean>(() => this.hasActiveShift() || this.isClosing());

  /** Un turno propio solo lo cierra su dueño o un supervisor. */
  readonly canCloseShift = computed<boolean>(() => {
    const shift = this.activeShift();
    return shift?.sharingMode !== 'INDIVIDUAL' || shift.openedBy === this.currentUser()?.id || this.supervisesShifts();
  });

  getShiftPaymentBreakdown(shift: CashShiftDto | null | undefined): {
    CASH: number;
    QR: number;
    CARD: number;
    TRANSFER: number;
  } {
    if (!shift) {
      return { CASH: 0, QR: 0, CARD: 0, TRANSFER: 0 };
    }
    const map = shift.salesByPaymentMethod;
    if (map && Object.keys(map).length > 0) {
      return {
        CASH: Number(map['CASH'] ?? shift.totalCashSales ?? 0),
        QR: Number(map['QR'] ?? 0),
        CARD: Number(map['CARD'] ?? shift.totalCardSales ?? 0),
        TRANSFER: Number(map['TRANSFER'] ?? 0),
      };
    }
    return {
      CASH: Number(shift.totalCashSales ?? 0),
      QR: Number(shift.totalOtherSales ?? 0),
      CARD: Number(shift.totalCardSales ?? 0),
      TRANSFER: 0,
    };
  }

  // Lista de comandas filtradas reactivamente
  readonly filteredOrders = computed<OrderDto[]>(() => {
    let list = this.financeService.shiftOrders();
    const cashier = this.filterCashier();
    const currentUserId = this.currentUser()?.id;
    const currentUsername = this.currentUser()?.username;

    if (cashier === 'MINE') {
      list = list.filter(
        (o) => (currentUserId && o.cashierId === currentUserId) || (currentUsername && o.cashierId === currentUsername)
      );
    } else if (cashier !== 'ALL') {
      list = list.filter((o) => o.cashierId === cashier || o.cashierName === cashier);
    }

    const method = this.filterPaymentMethod();
    if (method !== 'ALL') {
      list = list.filter((o) => o.paymentMethod?.toUpperCase() === method.toUpperCase());
    }

    const orderType = this.filterOrderType();
    if (orderType !== 'ALL') {
      list = list.filter((o) => (o.orderType || 'DINE_IN').toUpperCase() === orderType.toUpperCase());
    }

    const query = this.searchQuery().trim().toLowerCase();
    if (query) {
      list = list.filter(
        (o) =>
          o.ticketNumber?.toLowerCase().includes(query) ||
          o.id?.toLowerCase().includes(query) ||
          (o.notes && o.notes.toLowerCase().includes(query))
      );
    }

    return list;
  });

  // Lista de gastos filtrados

  readonly localPendingOrders = computed(() =>
    typeof this.posService.pendingOrders === 'function' ? this.posService.pendingOrders() : []
  );

  // Opciones únicas de cajeros que tienen ventas o turnos
  readonly availableCashiers = computed<{ id: string; label: string }[]>(() => {
    const map = new Map<string, string>();
    for (const ord of this.financeService.shiftOrders()) {
      const id = ord.cashierId || ord.cashierName;
      if (id && !map.has(id)) {
        map.set(id, ord.cashierName || ord.cashierId || 'Cajero');
      }
    }
    for (const sh of this.financeService.activeShifts()) {
      const id = sh.openedBy || sh.openedByName;
      if (id && !map.has(id)) {
        map.set(id, sh.openedByName || sh.openedBy || 'Cajero');
      }
    }
    return Array.from(map.entries()).map(([id, label]) => ({ id, label }));
  });

  constructor() {
    effect(() => {
      const branchId = this.currentBranchId();
      if (branchId) {
        untracked(() => this.refreshAll());
      }
    });
  }

  ngOnInit(): void {
    this.refreshAll();
    this.loadReceiptTemplates();

    // Auto-refresh silencioso cada 30 segundos
    this.autoRefreshSub = interval(30000)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.silentRefresh();
      });
  }

  ngOnDestroy(): void {
    this.autoRefreshSub?.unsubscribe();
  }

  /**
   * Refresco completo de datos.
   */
  refreshAll(): void {
    const branchId = this.currentBranchId();
    if (!branchId) return;

    this.financeService.loadCurrentShift(branchId).subscribe((shift) => {
      if (shift && !this.selectedShiftId()) {
        this.selectedShiftId.set(shift.id);
      }
      this.loadShiftOrders(this.activeShift()?.id);
    });

    this.financeService.loadActiveShifts(branchId).subscribe();
    this.financeService.loadExpenses(branchId).subscribe();
    this.financeService.loadAuthorizations(branchId).subscribe();
    void this.posService.refreshPendingCount?.();
  }

  async syncLocalPendingOrders(): Promise<void> {
    try {
      const res = await this.posService.syncPendingOrders();
      if (res && res.totalProcessed > 0) {
        this.notifService.success(`Se sincronizaron ${res.totalProcessed} ventas locales pendientes.`);
        this.refreshAll();
      } else {
        this.notifService.info('No hay ventas pendientes por sincronizar.');
      }
    } catch {
      this.notifService.error('No se pudieron sincronizar las ventas locales pendientes.');
    }
  }

  /**
   * Refresco silencioso periódico sin spinner de pantalla completa.
   */
  silentRefresh(): void {
    const branchId = this.currentBranchId();
    if (!branchId) return;

    this.financeService.loadCurrentShift(branchId).subscribe(() => {
      this.loadShiftOrders(this.activeShift()?.id);
    });
    this.financeService.loadActiveShifts(branchId).subscribe();
    this.financeService.loadExpenses(branchId).subscribe();
    this.financeService.loadAuthorizations(branchId).subscribe();
    void this.posService.refreshPendingCount?.();
  }

  /**
   * Cambia el turno enfocado (para vista multi-cajero).
   */
  selectShift(shiftId: string): void {
    this.selectedShiftId.set(shiftId);
    this.loadShiftOrders(shiftId);
  }

  /**
   * Carga las órdenes correspondientes a un turno específico.
   */
  loadShiftOrders(shiftId?: string): void {
    const targetShiftId = shiftId || this.activeShift()?.id;
    if (!targetShiftId) {
      this.financeService.shiftOrders.set([]);
      return;
    }
    this.financeService.loadShiftOrders(targetShiftId).subscribe();
  }

  // --- Acciones de Apertura y Cierre ---

  openPanel(kind: 'open-shift' | 'expense' | 'new-request'): void {
    this.panel.set({ kind });
    if (kind === 'open-shift') this.loadShiftCounters();
  }

  private loadShiftCounters(): void {
    this.shiftCounters.set(null);
    const branchId = this.currentBranchId();
    if (branchId) {
      this.financeService.shiftCounters(branchId).subscribe((options) => this.shiftCounters.set(options));
    }
  }

  closePanel(): void {
    this.panel.set(null);
  }

  confirmOpenShift({ initialCash, counterId }: OpenShiftChoice): void {
    const branchId = this.currentBranchId();
    if (!branchId) {
      this.notifService.error('No hay una sucursal activa asignada.');
      return;
    }

    this.isSubmitting.set(true);
    this.financeService.openShift({ branchId, initialCash, ...(counterId && { counterId }) }).subscribe({
      next: (newShift) => {
        this.isSubmitting.set(false);
        this.closePanel();
        this.selectedShiftId.set(newShift.id);
        // El primer paso del turno es verificar lo que hay para vender.
        if (newShift.counter) this.activeTab.set('counter');
        this.notifService.success('Turno de caja abierto correctamente.');
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmitting.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al abrir el turno de caja.';
        this.notifService.error(msg);
      },
    });
  }

  /** Inicia el cierre si nada quedaría fuera del conteo. */
  startClosing(): void {
    const shift = this.activeShift();
    if (!shift) return;
    if (this.pendingShiftAuthorizations().length > 0) {
      this.activeTab.set('authorizations');
      this.notifService.warning('Resuelve las autorizaciones pendientes antes de cerrar el turno.');
      return;
    }
    if (this.localPendingOrders().length > 0) {
      this.activeTab.set('orders');
      this.notifService.warning('Sincroniza las ventas pendientes antes de cerrar el turno.');
      return;
    }
    this.runShiftChange(this.financeService.startClosing(shift.id), 'Error al iniciar el cierre.', (closing) =>
      this.openClosing(closing)
    );
  }

  continueClosing(): void {
    const shift = this.activeShift();
    if (shift) this.openClosing(shift);
  }

  /** Abre el conteo de un turno en cierre o devuelto, con el avance guardado. */
  openClosing(shift: CashShiftDto): void {
    const isCorrection = shift.status === 'RETURNED';
    const stages = closingStages(shift);
    const correctsCash = stages.includes('CASH');
    this.panel.set(null);
    this.closingDraft.set({
      // Si no se devolvió la caja, se conserva lo ya contado.
      actualCash: isCorrection && correctsCash ? null : (shift.actualCash ?? null),
      notes: isCorrection ? '' : (shift.cashierNotes ?? ''),
      ...(shift.counter ? { counterNotes: isCorrection ? '' : (shift.counter.cashierNotes ?? '') } : {}),
    });
    this.closingStep.set(1);
    this.closingCounterEntries.set([]);
    this.closingCounterResult.set([]);

    if (!stages.includes('COUNTER')) {
      this.closingShift.set(shift);
      return;
    }
    this.isSubmitting.set(true);
    this.counterService.get(shift.id).subscribe({
      next: (count) => {
        this.isSubmitting.set(false);
        this.closingCounterEntries.set(toCounterEntries(count, (line) => line.countedQuantity));
        this.closingShift.set(shift);
      },
      error: () => {
        this.isSubmitting.set(false);
        this.notifService.error('No se pudo cargar el mostrador para contarlo.');
      },
    });
  }

  /** Volver conserva el avance; el turno sigue en cierre. */
  leaveClosing(): void {
    const shift = this.closingShift();
    if (!shift) return;
    if (shift.status !== 'CLOSING') {
      this.finishClosing();
      return;
    }
    this.runShiftChange(
      this.saveCounterCount(shift).pipe(switchMap(() => this.financeService.saveClosing(shift.id, this.closingDraft()))),
      'No se pudo guardar el conteo.',
      () => this.closingShift.set(null)
    );
  }

  confirmClosing(): void {
    const shift = this.closingShift();
    const { actualCash, notes, counterNotes } = this.closingDraft();
    if (!shift || actualCash === null) return;
    const request = { actualCash, notes: notes.trim() || undefined, counterNotes: counterNotes?.trim() || undefined };
    this.runShiftChange(
      this.saveCounterCount(shift).pipe(switchMap(() => this.financeService.closeShift(shift.id, request))),
      'Error al cerrar el turno.',
      (closed) => {
        this.closingShift.set(closed);
        this.loadCounterResult(closed);
      }
    );
  }

  private saveCounterCount(shift: CashShiftDto): Observable<unknown> {
    return closingStages(shift).includes('COUNTER')
      ? this.counterService.saveCount(shift.id, toCounterRequest(this.closingCounterEntries()))
      : of(null);
  }

  private loadCounterResult(closed: CashShiftDto): void {
    if (!closed.counter?.productsWithDifference) return;
    this.counterService.get(closed.id).subscribe({
      next: (count) => this.closingCounterResult.set(count.lines),
      error: () => this.closingCounterResult.set([]),
    });
  }

  cancelClosing(reason?: string): void {
    const shift = this.closingShift();
    if (!shift) return;
    this.runShiftChange(this.financeService.cancelClosing(shift.id, reason), 'Error al cancelar el cierre.', () => {
      this.closingShift.set(null);
      this.notifService.success('Cierre cancelado: el turno sigue abierto.');
    });
  }

  finishClosing(): void {
    this.closingShift.set(null);
    this.selectedShiftId.set(null);
    this.refreshAll();
  }

  private runShiftChange(
    request: Observable<CashShiftDto>,
    fallbackMessage: string,
    onSuccess: (shift: CashShiftDto) => void
  ): void {
    this.isSubmitting.set(true);
    request.subscribe({
      next: (shift) => {
        this.isSubmitting.set(false);
        onSuccess(shift);
      },
      error: (err) => {
        this.isSubmitting.set(false);
        this.notifService.error(err.error?.detail || err.error?.message || fallbackMessage);
      },
    });
  }

  // --- Modal de Detalle de Comanda ---

  viewOrderDetail(order: OrderDto): void {
    this.selectedOrder.set(order);
    this.isDetailModalOpen.set(true);
  }

  closeDetailModal(): void {
    this.isDetailModalOpen.set(false);
    this.selectedOrder.set(null);
  }

  loadReceiptTemplates(): void {
    if (!this.reportingService) return;
    const branchId = this.currentBranchId();
    this.reportingService.getTemplates('POS', 'SALES_RECEIPT').subscribe({
      next: (templates) => {
        const activeTemplates = (templates || []).filter((t) => t.isActive);
        this.availableReceiptTemplates.set(activeTemplates);
        this.reportingService?.resolveTemplate('POS', 'SALES_RECEIPT', branchId || undefined).subscribe({
          next: (defaultTpl) => {
            if (defaultTpl) {
              this.selectedReceiptTemplateId.set(defaultTpl.id);
            } else if (activeTemplates.length > 0) {
              this.selectedReceiptTemplateId.set(activeTemplates[0].id);
            }
          },
          error: () => {
            if (activeTemplates.length > 0) {
              this.selectedReceiptTemplateId.set(activeTemplates[0].id);
            }
          },
        });
      },
      error: () => {
        this.reportingService?.resolveTemplate('POS', 'SALES_RECEIPT', branchId || undefined).subscribe({
          next: (tpl) => {
            if (tpl) {
              this.availableReceiptTemplates.set([tpl]);
              this.selectedReceiptTemplateId.set(tpl.id);
            }
          },
        });
      },
    });
  }

  async printOrder(order: OrderDto): Promise<void> {
    try {
      this.isPrintingReceipt.set(true);
      this.notifService.info(`Enviando a impresión ticket #${order.ticketNumber}...`);

      let template: ReportTemplate | undefined;
      const selectedId = this.selectedReceiptTemplateId();
      if (selectedId) {
        template = this.availableReceiptTemplates().find((t) => t.id === selectedId);
      }

      if (!template && this.reportingService) {
        const branchId = this.currentBranchId() || undefined;
        try {
          template = await firstValueFrom(
            this.reportingService.resolveTemplate('POS', 'SALES_RECEIPT', branchId)
          );
        } catch {
          template = FALLBACK_POS_RECEIPT_TEMPLATE;
        }
      }

      if (!template) {
        template = FALLBACK_POS_RECEIPT_TEMPLATE;
      }

      const company = this.companyService?.printableCompany?.() ?? null;
      const branch =
        typeof this.branchContextService.activeBranch === 'function'
          ? this.branchContextService.activeBranch()
          : null;
      const brandName = company?.legalName || this.platformBrandingService?.brandName() || 'Tecton';
      const companyName = company?.legalName;
      const branchName = branch?.name;
      const cashierName = order.cashierName || this.currentUser()?.fullName || this.currentUser()?.username;

      const printData = this.reportPrintService.buildSalesReceiptData(order, {
        brandName,
        companyName,
        branchName,
        cashierName,
        company,
        branch,
      });

      await this.reportPrintService.printReceipt(template, printData);

      let updatedCount = (order.receiptPrintCount ?? 0) + 1;
      let updatedLastPrintedAt = new Date().toISOString();
      if (order.id) {
        try {
          const updatedOrder = await firstValueFrom(this.posService.recordOrderPrint(order.id));
          updatedCount = updatedOrder.receiptPrintCount ?? updatedCount;
          updatedLastPrintedAt = updatedOrder.lastPrintedAt ?? updatedLastPrintedAt;
        } catch {
          // Registro no bloqueante si falla red u offline
        }
      }
      this.applyOrderPrintMetadata(order.id, updatedCount, updatedLastPrintedAt);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Error al imprimir ticket.';
      this.notifService.error(msg);
    } finally {
      this.isPrintingReceipt.set(false);
    }
  }

  async printShiftSummary(): Promise<void> {
    const shift = this.activeShift();
    if (!shift) return;

    try {
      this.isPrintingReceipt.set(true);
      const branchId = this.currentBranchId();
      let template: ReportTemplate = FALLBACK_SHIFT_SUMMARY_TEMPLATE;

      if (this.reportingService) {
        try {
          template = await firstValueFrom(
            this.reportingService.resolveTemplate('FINANCE', 'SHIFT_SUMMARY', branchId)
          );
        } catch {
          template = FALLBACK_SHIFT_SUMMARY_TEMPLATE;
        }
      }

      const company = this.companyService?.printableCompany?.() ?? null;
      const branch =
        typeof this.branchContextService.activeBranch === 'function'
          ? this.branchContextService.activeBranch()
          : null;
      const data = this.reportPrintService.buildShiftSummaryData(shift, {
        company,
        branch,
        cashierName: this.currentUser()?.fullName || this.currentUser()?.username,
      });

      await this.reportPrintService.printDocument(
        template,
        data as unknown as Record<string, unknown>,
        `Resumen Turno #${data.shiftCode}`
      );
      this.notifService.success(`Resumen del turno #${data.shiftCode} enviado a impresión.`);
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Error al imprimir resumen de turno.';
      this.notifService.error(msg);
    } finally {
      this.isPrintingReceipt.set(false);
    }
  }

  private applyOrderPrintMetadata(
    orderId: string,
    receiptPrintCount: number,
    lastPrintedAt: string
  ): void {
    this.financeService.shiftOrders.update((orders) =>
      orders.map((item) =>
        item.id === orderId ? { ...item, receiptPrintCount, lastPrintedAt } : item
      )
    );
    const currentSelected = this.selectedOrder();
    if (currentSelected && currentSelected.id === orderId) {
      this.selectedOrder.set({
        ...currentSelected,
        receiptPrintCount,
        lastPrintedAt,
      });
    }
  }

  // --- Acciones de Gastos Menores ---

  confirmNewExpense(draft: ExpenseDraft): void {
    const branchId = this.currentBranchId();
    if (!branchId) return;

    const timezone = this.branchContextService.activeBranch?.()?.timezone;
    this.isSubmitting.set(true);
    this.financeService
      .createExpense({
        ...draft,
        branchId,
        cashShiftId: this.activeShift()?.id,
        expenseDate: todayInTimezone(timezone),
      })
      .subscribe({
        next: (created) => {
          this.isSubmitting.set(false);
          this.closePanel();
          if (created.approvalStatus === 'PENDING_APPROVAL') {
            this.notifService.info('Gasto registrado: queda pendiente de autorización del supervisor.');
          } else {
            this.notifService.success('Gasto registrado y autorizado.');
          }
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmitting.set(false);
          const msg = err.error?.detail || err.error?.message || 'Error al registrar el gasto.';
          this.notifService.error(msg);
        },
      });
  }


  // --- Anulación de ventas (ADR-0019 / TASK-1128) ---

  openCancellation(order: OrderDto): void {
    this.closeDetailModal();
    this.selfAuthorizesCancellation.set(false);
    this.panel.set({ kind: 'cancel-sale', order });
    const branchId = this.currentBranchId();
    if (branchId) {
      this.financeService
        .selfAuthorization(branchId)
        .subscribe((selfAuthorizes) => this.selfAuthorizesCancellation.set(selfAuthorizes));
    }
  }

  confirmCancellation(draft: CancellationDraft): void {
    const order = this.orderToCancel();
    if (!order) return;
    const approvedId = this.approvedCancellation()?.id;
    if (approvedId || this.selfAuthorizesCancellation()) {
      this.executeCancellation(order.id, draft, approvedId);
    } else {
      this.requestCancellation(order, draft);
    }
  }

  private executeCancellation(orderId: string, draft: CancellationDraft, authorizationId?: string): void {
    const policy = this.cancellationPolicy() as CancellationPolicyType;
    const request: CancelOrderRequest = {
      cancellationReason: draft.reason,
      cancellationNotes: draft.notes,
      refundMethod: draft.refundMethod,
      ...(draft.refundSource ? { refundSource: draft.refundSource } : {}),
      wasPrepared: draft.wasPrepared,
      authorizationRequestId: authorizationId,
      ...(policy === 'KITCHEN_PREP_CHECK'
        ? {}
        : {
            cancellationPolicy: policy,
            stockDisposition: policy === 'NO_PHYSICAL_IMPACT' ? ('NONE' as const) : draft.stockDisposition,
          }),
    };

    this.isSubmittingCancel.set(true);
    this.posService.cancelOrder(orderId, request).subscribe({
      next: (cancelled) => {
        this.isSubmittingCancel.set(false);
        this.notifService.success(`Venta #${cancelled.ticketNumber} anulada.`);
        this.closePanel();
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmittingCancel.set(false);
        this.notifService.error(err.error?.detail || 'No se pudo anular la venta.');
      },
    });
  }

  private requestCancellation(order: OrderDto, draft: CancellationDraft): void {
    const branchId = this.currentBranchId();
    if (!branchId) return;
    const justification = `Anulación de la venta #${order.ticketNumber}: ${cancellationReasonLabel(draft.reason)}. ${draft.notes ?? ''}`;

    this.isSubmittingCancel.set(true);
    this.financeService
      .createAuthorization({
        branchId,
        cashShiftId: this.activeShift()?.id,
        requestType: 'ORDER_CANCELLATION',
        referenceId: order.id,
        amount: order.totalAmount,
        justification: justification.trim(),
        payload: { ticketNumber: order.ticketNumber, ...draft },
      })
      .subscribe({
        next: () => {
          this.isSubmittingCancel.set(false);
          this.notifService.info('Solicitud de anulación enviada. La venta no cambia hasta que se apruebe.');
          this.closePanel();
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmittingCancel.set(false);
          this.notifService.error(err.error?.detail || 'No se pudo enviar la solicitud de anulación.');
        },
      });
  }

  /** La anulación parte de la venta: se elige en la lista. */
  pickSaleToCancel(): void {
    this.closePanel();
    this.onContextTabChange('orders');
    this.notifService.info('Elige la venta y usa "Anular".');
  }

  requestExtraction(draft: ExtractionDraft): void {
    const shift = this.activeShift();
    if (!shift) return;
    this.isSubmitting.set(true);
    this.financeService
      .createAuthorization({
        branchId: shift.branchId,
        cashShiftId: shift.id,
        requestType: 'WAREHOUSE_EXTRACTION',
        justification: draft.justification || undefined,
        payload: draft.payload,
      })
      .subscribe({
        next: () => {
          this.isSubmitting.set(false);
          this.closePanel();
          this.onContextTabChange('authorizations');
          this.notifService.info('Extracción pedida. El stock se mueve cuando se apruebe.');
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmitting.set(false);
          this.notifService.error(err.error?.detail || 'No se pudo pedir la extracción.');
        },
      });
  }

  onCashierRequestPin(authId: string): void {
    const authorization = this.financeService.authorizations().find((a) => a.id === authId);
    if (authorization) {
      this.panel.set({ kind: 'authorize', authorization });
    }
  }

  openAuthorizeAll(): void {
    this.panel.set({ kind: 'authorize-all', authorizations: this.batch().approvable });
  }

  /** Comprueba el PIN antes de empezar: uno inválido no debe intentarse solicitud por solicitud. */
  confirmAuthorizeAll(pin: string): void {
    const authorizations = this.authorizationsToApprove();
    const branchId = this.currentBranchId();
    if (!authorizations || !branchId) return;

    this.isSubmitting.set(true);
    this.financeService
      .validateSupervisorPin({ branchId, pin })
      .pipe(
        concatMap(({ valid }) => {
          if (!valid) return throwError(() => ({ error: { detail: 'El PIN de supervisor no es válido.' } }));
          return from(authorizations).pipe(
            concatMap((auth) =>
              this.financeService
                .approveAuthorizationWithPin(auth.id, pin, 'Aprobado en bloque desde Caja')
                .pipe(
                  map((approved) => ({ approved, failure: null as string | null })),
                  catchError((err) => of({ approved: null, failure: this.authorizationFailure(err) }))
                )
            ),
            toArray()
          );
        })
      )
      .subscribe({
        next: (results) => {
          this.isSubmitting.set(false);
          this.closePanel();
          this.reportBatch(results.filter((r) => r.approved).length, results.flatMap((r) => r.failure ?? []));
          results.forEach((r) => r.approved && this.applyApprovedCancellation(r.approved));
          this.refreshAll();
        },
        error: (err) => {
          this.isSubmitting.set(false);
          this.notifService.error(this.authorizationFailure(err));
        },
      });
  }

  private reportBatch(approved: number, failures: string[]): void {
    const done = `${approved} ${approved === 1 ? 'autorizada' : 'autorizadas'}`;
    if (!failures.length) {
      this.notifService.success(`${approved} ${approved === 1 ? 'solicitud autorizada' : 'solicitudes autorizadas'}.`);
      return;
    }
    const left = `${failures.length} ${failures.length === 1 ? 'sigue pendiente' : 'siguen pendientes'}`;
    this.notifService.error(`${done} y ${left}: ${failures[0]}`);
  }

  private authorizationFailure(err: { error?: { detail?: string; message?: string } }): string {
    return err.error?.detail || err.error?.message || 'No se pudo autorizar la solicitud.';
  }

  /** La anulación recién aprobada se ejecuta con lo que se pidió; sin ese detalle, se vuelve a abrir la venta. */
  private applyApprovedCancellation(authorization: ShiftAuthorizationDto): void {
    const requested = authorization.payload as (CancellationDraft & { ticketNumber: string }) | null | undefined;
    if (authorization.requestType !== 'ORDER_CANCELLATION' || !authorization.referenceId) return;
    if (requested?.reason) {
      const { reason, notes, refundMethod, wasPrepared, stockDisposition } = requested;
      this.executeCancellation(
        authorization.referenceId,
        { reason, notes, refundMethod, wasPrepared, stockDisposition },
        authorization.id
      );
      return;
    }
    const order = this.financeService.shiftOrders().find((o) => o.id === authorization.referenceId);
    if (order) {
      this.openCancellation(order);
    }
  }

  confirmAuthorizeWithPin(decision: { pin: string; notes?: string; refundSource?: string }): void {
    const authorization = this.authorizationToApprove();
    if (!authorization) return;

    this.isSubmitting.set(true);
    this.financeService
      .approveAuthorizationWithPin(authorization.id, decision.pin, decision.notes, decision.refundSource)
      .subscribe({
      next: (approved) => {
        this.isSubmitting.set(false);
        this.closePanel();
        this.notifService.success('Solicitud autorizada.');
        this.applyApprovedCancellation(approved);
        this.refreshAll();
      },
      error: (err) => {
        this.isSubmitting.set(false);
        this.notifService.error(this.authorizationFailure(err));
      },
    });
  }

  // --- Mis Turnos (TASK-1126) ---

  viewShiftDetail(shiftId: string): void {
    this.closePanel();
    this.reviewedShift.set(null);
    this.reviewingShiftId.set(shiftId);
  }

  onReviewLoaded(shift: CashShiftDto): void {
    this.reviewedShift.set(shift);
  }

  leaveReview(): void {
    this.reviewingShiftId.set(null);
  }

  /** El subnivel abierto es un cierre o la revisión de un turno. */
  leaveSublevel(): void {
    if (this.closingShift()) this.leaveClosing();
    else this.leaveReview();
  }
}
