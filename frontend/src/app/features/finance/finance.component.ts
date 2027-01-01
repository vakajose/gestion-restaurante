import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable, catchError, concatMap, from, map, of, toArray } from 'rxjs';
import {
  CashShiftDto,
  ServiceSessionOverviewDto,
  ShiftAuthorizationDto,
  formatShiftStatusLabel,
} from '../../core/models/finance.models';
import { DigitalRefundSource } from '../../core/models/pos.models';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { ReplenishmentPreviewDto, ReplenishmentRunDto } from '../../core/models/replenishment.models';
import { ReplenishmentService } from '../../core/services/replenishment.service';
import { FinanceService } from '../../core/services/finance.service';
import {
  ModalComponent,
  ModuleContextChipsComponent,
  ModuleContextExtension,
  ModuleContextTab,
  PageWrapperComponent,
} from '../../shared/components/ui';
import { exportToCsv } from '../../shared/utils/csv-exporter';
import { todayInTimezone } from '../../shared/utils/business-date.utils';
import { JornadasViewComponent } from './components/jornadas-view/jornadas-view.component';
import { OpenSessionDrawerComponent, SessionSelection } from './components/open-session-drawer/open-session-drawer.component';
import { SessionSummaryDrawerComponent } from './components/session-summary-drawer/session-summary-drawer.component';
import { ShiftCashDifferenceComponent } from './components/shift-cash-difference/shift-cash-difference.component';
import { ShiftReviewComponent } from './components/shift-review/shift-review.component';
import { SupervisionAuthorizationsComponent } from './components/supervision-authorizations/supervision-authorizations.component';
import {
  DEFAULT_SHIFT_FILTERS,
  ShiftFilters,
  SupervisionShiftsComponent,
} from './components/supervision-shifts/supervision-shifts.component';

type Section = 'sessions' | 'shifts' | 'authorizations';
type Panel = { kind: 'open-session' } | { kind: 'replenish' } | { kind: 'session-summary'; overview: ServiceSessionOverviewDto };

const HISTORY_LIMIT = 200;
const SESSIONS_LIMIT = 50;

/** Supervisión de Ventas (especificación §6.2): Jornadas, Turnos y Autorizaciones. */
@Component({
  selector: 'app-finance',
  standalone: true,
  imports: [
    DatePipe,
    ModalComponent,
    ModuleContextChipsComponent,
    PageWrapperComponent,
    JornadasViewComponent,
    OpenSessionDrawerComponent,
    SessionSummaryDrawerComponent,
    ShiftCashDifferenceComponent,
    ShiftReviewComponent,
    SupervisionAuthorizationsComponent,
    SupervisionShiftsComponent,
  ],
  templateUrl: './finance.component.html',
})
export class FinanceComponent {
  private readonly financeService = inject(FinanceService);
  private readonly authService = inject(AuthService);
  private readonly branchContext = inject(BranchContextService);
  private readonly replenishmentService = inject(ReplenishmentService);
  private readonly router = inject(Router);
  private readonly queryParams = toSignal(inject(ActivatedRoute).queryParamMap);

  readonly branchId = computed(
    () => this.branchContext.activeBranchId() || this.authService.currentUser()?.branchId || undefined
  );
  readonly today = computed(() => todayInTimezone(this.timezone()));
  private readonly timezone = computed(() => this.branchContext.activeBranch?.()?.timezone || 'America/La_Paz');

  readonly section = signal<Section>('sessions');
  readonly reviewing = signal<string | null>(null);
  private readonly reviewed = signal<CashShiftDto | null>(null);
  readonly panel = signal<Panel | null>(null);
  readonly closingSession = signal<ServiceSessionOverviewDto | null>(null);
  readonly submitting = signal(false);
  readonly feedback = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  readonly filters = signal<ShiftFilters>(DEFAULT_SHIFT_FILTERS);
  private readonly history = signal<CashShiftDto[]>([]);
  private readonly reviewQueue = signal<CashShiftDto[]>([]);

  readonly authorizations = this.financeService.authorizations;
  readonly pendingAuthorizations = this.financeService.pendingAuthorizationCount;
  readonly currentSession = this.financeService.activeServiceSession;
  readonly pastSessions = computed(() =>
    this.financeService.serviceSessions().filter((o) => o.session.id !== this.currentSession()?.session.id)
  );
  readonly olderToReview = computed(
    () =>
      this.reviewQueue().filter((s) => todayInTimezone(this.timezone(), new Date(s.openedAt)) < this.today()).length
  );

  /** El rango y el estado los filtra el servidor; el cajero y la diferencia, la pantalla. */
  private readonly historyQuery = computed(
    () => {
      const { start, end, status } = this.filters();
      return { start, end, status };
    },
    { equal: (a, b) => a.start === b.start && a.end === b.end && a.status === b.status }
  );
  readonly shifts = computed(() => {
    const { cashierId, difference } = this.filters();
    return this.history().filter((shift) => {
      if (cashierId !== 'ALL' && shift.openedBy !== cashierId) return false;
      const amount = shift.difference;
      if (difference === 'ALL') return true;
      if (amount === null || amount === undefined) return false;
      return difference === 'SHORT' ? amount < 0 : difference === 'OVER' ? amount > 0 : amount === 0;
    });
  });
  readonly cashiers = computed(() => {
    const names = new Map(this.history().map((s) => [s.openedBy, s.openedByName || 'Cajero']));
    return Array.from(names, ([id, name]) => ({ id, name }));
  });

  readonly contextTabs = computed<ModuleContextTab[]>(() => [
    { key: 'sessions', label: 'Jornadas', icon: 'receipt-list', testId: 'tab-sessions' },
    { key: 'shifts', label: 'Turnos', icon: 'chart-square', testId: 'tab-shifts' },
    {
      key: 'authorizations',
      label: 'Autorizaciones',
      icon: 'shield-user',
      badge: this.pendingAuthorizations() || null,
      testId: 'tab-authorizations',
    },
  ]);

  readonly reviewExtension = computed<ModuleContextExtension | null>(() => {
    if (!this.reviewing()) return null;
    const shift = this.reviewed();
    return {
      backLabel: this.section() === 'shifts' ? 'Volver a Turnos' : 'Volver a Jornadas',
      label: shift ? `Turno de ${shift.openedByName || 'Cajero'}` : 'Turno',
      badge: shift ? formatShiftStatusLabel(shift.status) : null,
    };
  });

  /** Lo que la jornada abierta hizo con la reposición, y si hay algo que reponer. */
  readonly replenishmentRun = signal<ReplenishmentRunDto | null>(null);
  private readonly replenishmentPlan = signal<ReplenishmentPreviewDto | null>(null);
  readonly canReplenish = computed(() => (this.replenishmentPlan()?.counters.length ?? 0) > 0);
  private readonly replenishmentVersion = signal(0);
  private readonly currentSessionId = computed(() => this.currentSession()?.session.id ?? null);
  /** Al volver de ajustar en Inventario se reabre el panel de la jornada. */
  private reopenSession = false;

  readonly closingShifts = computed(
    () => this.closingSession()?.shifts.filter((s) => s.status === 'IN_REVIEW') ?? []
  );
  readonly sessionSummary = computed(() => {
    const panel = this.panel();
    return panel?.kind === 'session-summary' ? panel.overview : null;
  });

  constructor() {
    effect(() => {
      const sessionId = this.currentSessionId();
      this.replenishmentVersion();
      untracked(() => this.loadReplenishment(sessionId));
    });
    effect(() => {
      this.reopenSession = !!this.queryParams()?.get('openSession');
    });
    effect(() => {
      const tab = this.queryParams()?.get('tab');
      if (tab === 'sessions' || tab === 'shifts' || tab === 'authorizations') {
        untracked(() => this.changeSection(tab));
      }
    });
    effect(() => {
      if (this.branchId()) untracked(() => this.refresh());
    });
    effect(() => {
      this.historyQuery();
      untracked(() => this.loadHistory());
    });
  }

  private refresh(): void {
    const branchId = this.branchId();
    this.financeService.loadServiceSessions(branchId, SESSIONS_LIMIT).subscribe(() => {
      if (!this.reopenSession) return;
      this.reopenSession = false;
      this.panel.set({ kind: this.currentSession() ? 'replenish' : 'open-session' });
    });
    this.replenishmentVersion.update((version) => version + 1);
    this.financeService.loadAuthorizations(branchId).subscribe();
    this.financeService
      .getShiftsHistory({ branchId, status: 'IN_REVIEW', limit: HISTORY_LIMIT })
      .subscribe({ next: (shifts) => this.reviewQueue.set(shifts ?? []), error: () => this.reviewQueue.set([]) });
  }

  private loadReplenishment(sessionId: string | null): void {
    const branchId = this.branchId();
    this.replenishmentRun.set(null);
    this.replenishmentPlan.set(null);
    if (!sessionId || !branchId) return;
    this.replenishmentService.run(sessionId).subscribe({
      next: (run) => this.replenishmentRun.set(run),
      error: () => this.replenishmentRun.set(null),
    });
    this.replenishmentService.preview(branchId).subscribe({
      next: (plan) => this.replenishmentPlan.set(plan),
      error: () => this.replenishmentPlan.set(null),
    });
  }

  private loadHistory(): void {
    const { start, end, status } = this.historyQuery();
    if (!this.branchId()) return;
    this.financeService
      .getShiftsHistory({
        branchId: this.branchId(),
        startDate: start || undefined,
        endDate: end || undefined,
        status: status === 'ALL' ? undefined : status,
        limit: HISTORY_LIMIT,
      })
      .subscribe({
        next: (shifts) => this.history.set(shifts ?? []),
        error: () => {
          this.history.set([]);
          this.feedback.set({ type: 'error', text: 'No se pudieron cargar los turnos.' });
        },
      });
  }

  reload(): void {
    this.refresh();
    this.loadHistory();
  }

  changeSection(key: string): void {
    if (key === 'sessions' || key === 'shifts' || key === 'authorizations') {
      this.section.set(key);
      this.reviewing.set(null);
      this.panel.set(null);
    }
  }

  showReviewQueue(): void {
    this.filters.set(DEFAULT_SHIFT_FILTERS);
    this.changeSection('shifts');
  }

  openReview(shiftId: string): void {
    this.panel.set(null);
    this.feedback.set(null);
    this.reviewed.set(null);
    this.reviewing.set(shiftId);
  }

  closeReview(): void {
    this.reviewing.set(null);
  }

  onReviewLoaded(shift: CashShiftDto): void {
    this.reviewed.set(shift);
  }

  openSessionPanel(): void {
    this.feedback.set(null);
    this.panel.set({ kind: 'open-session' });
  }

  openReplenishPanel(): void {
    this.feedback.set(null);
    this.panel.set({ kind: 'replenish' });
  }

  replenishNow(): void {
    const branchId = this.branchId();
    const sessionId = this.currentSessionId();
    if (!branchId || !sessionId) return;
    this.run(
      this.replenishmentService.decide(sessionId, branchId, false),
      'No se pudo reponer el mostrador.',
      () => {
        this.panel.set(null);
        return 'Mostrador repuesto.';
      }
    );
  }

  adjustInInventory(counterId: string): void {
    void this.router.navigate(['/inventory'], { queryParams: { tab: 'warehouses', replenish: counterId } });
  }

  showSessionSummary(overview: ServiceSessionOverviewDto): void {
    this.panel.set({ kind: 'session-summary', overview });
  }

  openSession(selection: SessionSelection): void {
    const branchId = this.branchId();
    if (!branchId) return;
    const { replenishment, ...request } = selection;
    const opening = this.financeService.openServiceSession({ branchId, ...request }).pipe(
      concatMap((overview) => {
        if (!replenishment) return of({ overview, failure: null as string | null });
        return this.replenishmentService.decide(overview.session.id, branchId, replenishment === 'SKIP').pipe(
          map(() => ({ overview, failure: null as string | null })),
          // La jornada ya quedó abierta: la reposición se puede repetir desde Jornadas.
          catchError((err) => of({ overview, failure: (err?.error?.detail as string) || 'Inténtalo desde Jornadas.' }))
        );
      })
    );
    this.run(opening, 'No se pudo abrir la jornada.', ({ overview, failure }) => {
      this.panel.set(null);
      if (failure) {
        return { type: 'error', text: `La jornada se abrió, pero no se repuso el mostrador. ${failure}` };
      }
      const names = overview.session.menuNames?.join(' + ') || overview.session.dailyMenuName || 'Catálogo Completo';
      return `Jornada configurada (${names}).`;
    });
  }

  /** Con turnos en revisión pide confirmar primero (especificación §3.9). */
  requestClose(overview: ServiceSessionOverviewDto): void {
    this.closingSession.set(overview);
    if (this.closingShifts().length === 0) this.closeSession();
  }

  closeSession(): void {
    const overview = this.closingSession();
    if (!overview) return;
    this.closingSession.set(null);
    this.run(this.financeService.closeServiceSession(overview.session.id), 'No se pudo cerrar la jornada.', (closed) => {
      this.showSessionSummary(closed);
      return 'Jornada cerrada.';
    });
  }

  consolidate(shiftIds: string[]): void {
    this.run(
      this.financeService.consolidateBalanced(shiftIds),
      'No se pudieron consolidar los turnos.',
      (shifts) => (shifts.length === 1 ? '1 turno consolidado.' : `${shifts.length} turnos consolidados.`)
    );
  }

  approve(event: { id: string; notes?: string; refundSource?: DigitalRefundSource }): void {
    this.run(
      this.financeService.approveAuthorization(event.id, event.notes, event.refundSource),
      'No se pudo aprobar la solicitud.',
      () => 'Solicitud aprobada.'
    );
  }

  reject(event: { id: string; reason: string }): void {
    this.run(
      this.financeService.rejectAuthorization(event.id, event.reason),
      'No se pudo rechazar la solicitud.',
      () => 'Solicitud rechazada.'
    );
  }

  /** Aprueba una por una: si alguna falla, las demás siguen y se avisa cuántas quedaron. */
  approveMany(authorizations: ShiftAuthorizationDto[]): void {
    const approvals = from(authorizations).pipe(
      concatMap((auth) =>
        this.financeService.approveAuthorization(auth.id, 'Aprobado en bloque desde Supervisión').pipe(
          map(() => true),
          catchError(() => of(false))
        )
      ),
      toArray()
    );
    this.run(approvals, 'No se pudieron aprobar las solicitudes.', (results) => {
      const failed = results.filter((ok) => !ok).length;
      return failed
        ? `${results.length - failed} aprobadas; ${failed} no se pudieron aprobar y siguen pendientes.`
        : `${results.length} solicitudes aprobadas.`;
    });
  }

  private run<T>(
    request: Observable<T>,
    failure: string,
    success: (result: T) => string | { type: 'error'; text: string }
  ): void {
    this.submitting.set(true);
    this.feedback.set(null);
    request.subscribe({
      next: (result) => {
        this.submitting.set(false);
        const message = success(result);
        this.feedback.set(typeof message === 'string' ? { type: 'success', text: message } : message);
        this.reload();
      },
      error: (err) => {
        this.submitting.set(false);
        const text = err?.problemDetail?.detail || err?.error?.detail || err?.error?.message || failure;
        this.feedback.set({ type: 'error', text });
      },
    });
  }

  exportShifts(): void {
    const headers = [
      'ID Turno',
      'Cajero',
      'Apertura',
      'Cierre',
      'Fondo Inicial (Bs.)',
      'Ventas Efectivo (Bs.)',
      'Ventas Tarjeta (Bs.)',
      'Otras Ventas (Bs.)',
      'Gastos (Bs.)',
      'Devoluciones en Efectivo (Bs.)',
      'Efectivo Esperado (Bs.)',
      'Efectivo Contado (Bs.)',
      'Diferencia (Bs.)',
      'Estado',
    ];
    const amount = (value: number | null | undefined) => (value === null || value === undefined ? 'N/A' : value.toFixed(2));
    const rows = this.shifts().map((s) => [
      s.id,
      s.openedByName || 'Cajero',
      s.openedAt || '',
      s.closedAt || 'EN CURSO',
      amount(s.initialCash),
      amount(s.totalCashSales),
      amount(s.totalCardSales),
      amount(s.totalOtherSales),
      amount(s.totalCashExpenses),
      amount(s.totalCashRefunds ?? 0),
      amount(s.expectedCash),
      amount(s.actualCash),
      amount(s.difference),
      formatShiftStatusLabel(s.status),
    ]);
    exportToCsv(`turnos_${this.today()}.csv`, headers, rows);
  }
}
