import { Injectable, inject, signal, computed } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, tap, catchError, map, of } from 'rxjs';
import {
  CashShiftDto,
  CloseShiftRequest,
  CreateExpenseRequest,
  ExpenseApprovalRequest,
  ExpenseDto,
  OpenShiftRequest,
  ShiftCounterOptions,
  ServiceSessionOverviewDto,
  ShiftCountDraft,
  ShiftAuditDetailDto,
  ShiftAuthorizationDto,
  CreateShiftAuthorizationRequest,
  ValidatePinRequest,
  ValidatePinResponse,
} from '../models/finance.models';
import { ConfigureServiceSessionRequest } from '../models/catalog.models';
import { OrderDto } from '../models/pos.models';
import { AuthService } from './auth.service';
import { LocalShiftRepository } from '../repositories/local-shift.repository';
import { ActiveShiftEntity } from '../models/pos.models';

export interface ShiftHistoryFilters {
  branchId?: string;
  startDate?: string;
  endDate?: string;
  cashierId?: string;
  status?: string;
  discrepancyType?: string;
  limit?: number;
}

@Injectable({
  providedIn: 'root',
})
export class FinanceService {
  private readonly http = inject(HttpClient);
  private readonly authService = inject(AuthService);
  private readonly localShiftRepo = inject(LocalShiftRepository);
  private readonly baseUrl = '/api/v1/finance';

  // Estados Reactivos con Signals
  readonly currentShift = signal<CashShiftDto | null>(null);
  readonly activeShifts = signal<CashShiftDto[]>([]);
  readonly shiftOrders = signal<OrderDto[]>([]);
  readonly shifts = signal<CashShiftDto[]>([]);
  readonly expenses = signal<ExpenseDto[]>([]);
  readonly authorizations = signal<ShiftAuthorizationDto[]>([]);
  readonly serviceSessions = signal<ServiceSessionOverviewDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // Estados Computados
  readonly hasOpenShift = computed(() => this.currentShift()?.status === 'OPEN');

  readonly activeServiceSession = computed<ServiceSessionOverviewDto | null>(
    () =>
      this.serviceSessions().find(
        (s) => s.session.status === 'ACTIVE' || s.session.status === 'CONFIGURED'
      ) ?? null
  );

  readonly pendingApprovalCount = computed(
    () => this.expenses().filter((e) => e.approvalStatus === 'PENDING_APPROVAL').length
  );

  readonly pendingAuthorizationCount = computed(
    () => this.authorizations().filter((a) => a.status === 'PENDING').length
  );

  readonly totalApprovedExpenses = computed(() =>
    this.expenses()
      .filter((e) => e.approvalStatus === 'APPROVED' && e.paidFromCashDrawer)
      .reduce((sum, e) => sum + (e.amount || 0), 0)
  );

  readonly isShiftClosing = computed(() => this.currentShift()?.status === 'CLOSING');

  /** El conteo es ciego: solo existe cuando el servidor lo envía (supervisión o turno ya contado). */
  readonly expectedDrawerCash = computed<number | null>(() => this.currentShift()?.expectedCash ?? null);

  /**
   * Carga el turno en curso (abierto o en cierre) para la sucursal activa.
   */
  loadCurrentShift(branchId?: string): Observable<CashShiftDto | null> {
    const effectiveBranchId = branchId || this.authService.currentUser()?.branchId;
    if (!effectiveBranchId) {
      this.currentShift.set(null);
      return of(null);
    }

    this.isLoading.set(true);
    const params = new HttpParams().set('branchId', effectiveBranchId);

    return this.http.get<CashShiftDto>(`${this.baseUrl}/shifts/current`, { params }).pipe(
      tap((shift) => {
        this.currentShift.set(shift || null);
        this.isLoading.set(false);
        this.errorMessage.set(null);
        if (shift && shift.status === 'OPEN') {
          this.syncActiveShiftToDexie(shift);
        } else {
          this.clearActiveShiftFromDexie();
        }
      }),
      catchError((err) => {
        this.isLoading.set(false);
        if (err.status === 204) {
          this.currentShift.set(null);
          this.clearActiveShiftFromDexie();
          return of(null);
        }
        this.errorMessage.set('No se pudo cargar el turno actual.');
        return of(null);
      })
    );
  }

  /** Sin conexión o sin respuesta no se pregunta: el servidor asigna el mostrador al abrir. */
  shiftCounters(branchId: string): Observable<ShiftCounterOptions | null> {
    return this.http
      .get<ShiftCounterOptions>(`${this.baseUrl}/shifts/counters`, { params: { branchId } })
      .pipe(catchError(() => of(null)));
  }

  /**
   * Abre un nuevo turno de caja.
   */
  openShift(request: OpenShiftRequest): Observable<CashShiftDto> {
    this.isLoading.set(true);
    return this.http.post<CashShiftDto>(`${this.baseUrl}/shifts/open`, request).pipe(
      tap((newShift) => {
        this.currentShift.set(newShift);
        this.shifts.update((list) => [newShift, ...list.filter((s) => s.id !== newShift.id)]);
        this.isLoading.set(false);
        this.errorMessage.set(null);
        this.syncActiveShiftToDexie(newShift);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al abrir el turno de caja';
        this.errorMessage.set(msg);
        throw err;
      })
    );
  }

  /** Inicia el cierre: pausa ventas y movimientos del turno. */
  startClosing(shiftId: string): Observable<CashShiftDto> {
    return this.changeShift(this.http.post<CashShiftDto>(this.shiftUrl(shiftId, 'closing'), {}), 'Error al iniciar el cierre');
  }

  /** Guarda el avance del conteo para retomarlo después. */
  saveClosing(shiftId: string, draft: ShiftCountDraft): Observable<CashShiftDto> {
    return this.changeShift(this.http.put<CashShiftDto>(this.shiftUrl(shiftId, 'closing'), draft), 'Error al guardar el conteo');
  }

  /** Cancela el cierre y reanuda el turno. El motivo es obligatorio si lo inició otra persona. */
  cancelClosing(shiftId: string, reason?: string): Observable<CashShiftDto> {
    return this.changeShift(
      this.http.post<CashShiftDto>(this.shiftUrl(shiftId, 'closing/cancel'), { reason }),
      'Error al cancelar el cierre'
    );
  }

  /** Confirma el conteo del cierre o la corrección de un turno devuelto. */
  closeShift(shiftId: string, request: CloseShiftRequest): Observable<CashShiftDto> {
    return this.changeShift(this.http.post<CashShiftDto>(this.shiftUrl(shiftId, 'close'), request), 'Error al cerrar el turno');
  }

  /** Devuelve al cajero un turno en revisión (supervisor). */
  returnShift(shiftId: string, reason: string, kind?: 'CASH' | 'COUNTER'): Observable<CashShiftDto> {
    return this.changeShift(
      this.http.post<CashShiftDto>(this.shiftUrl(shiftId, 'return'), { reason, kind }),
      'Error al devolver el turno'
    );
  }

  /** Consolida un turno en revisión (supervisor). La nota es obligatoria si hay diferencia. */
  consolidateShift(shiftId: string, notes?: string): Observable<CashShiftDto> {
    return this.changeShift(
      this.http.post<CashShiftDto>(this.shiftUrl(shiftId, 'consolidate'), notes ? { notes } : {}),
      'Error al consolidar el turno'
    );
  }

  /** Consolida de una vez los turnos en revisión sin diferencia (supervisor). */
  consolidateBalanced(shiftIds: string[]): Observable<CashShiftDto[]> {
    return this.http
      .post<CashShiftDto[]>(`${this.baseUrl}/shifts/consolidate-balanced`, { shiftIds })
      .pipe(tap((shifts) => shifts.forEach((shift) => this.applyShift(shift))));
  }

  /** Regresa a revisión un turno consolidado (supervisor). */
  reopenShift(shiftId: string, reason: string): Observable<CashShiftDto> {
    return this.changeShift(this.http.post<CashShiftDto>(this.shiftUrl(shiftId, 'reopen'), { reason }), 'Error al reabrir el turno');
  }

  private shiftUrl(shiftId: string, action: string): string {
    return `${this.baseUrl}/shifts/${shiftId}/${action}`;
  }

  private changeShift(request: Observable<CashShiftDto>, fallbackMessage: string): Observable<CashShiftDto> {
    this.isLoading.set(true);
    return request.pipe(
      tap((shift) => {
        this.isLoading.set(false);
        this.errorMessage.set(null);
        this.applyShift(shift);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        this.errorMessage.set(err.error?.detail || err.error?.message || fallbackMessage);
        throw err;
      })
    );
  }

  /** Refleja el nuevo estado del turno en todas las listas. */
  private applyShift(shift: CashShiftDto): void {
    const inCourse = shift.status === 'OPEN' || shift.status === 'CLOSING';
    const replace = (list: CashShiftDto[]): CashShiftDto[] => list.map((s) => (s.id === shift.id ? shift : s));
    this.shifts.update(replace);
    this.activeShifts.update((list) => (inCourse ? replace(list) : list.filter((s) => s.id !== shift.id)));
    if (this.currentShift()?.id === shift.id) {
      this.currentShift.set(inCourse ? shift : null);
      if (shift.status === 'OPEN') {
        void this.syncActiveShiftToDexie(shift);
      } else {
        void this.clearActiveShiftFromDexie();
      }
    }
  }

  /**
   * Carga el historial de turnos de caja para la sucursal.
   */
  loadShifts(branchId?: string): Observable<CashShiftDto[]> {
    this.isLoading.set(true);
    let params = new HttpParams();
    const effectiveBranchId = branchId || this.authService.currentUser()?.branchId;
    if (effectiveBranchId) {
      params = params.set('branchId', effectiveBranchId);
    }

    return this.http.get<CashShiftDto[]>(`${this.baseUrl}/shifts`, { params }).pipe(
      tap((data) => {
        this.shifts.set(data || []);
        this.isLoading.set(false);
      }),
      catchError(() => {
        this.isLoading.set(false);
        this.errorMessage.set('Error al cargar historial de turnos.');
        return of([]);
      })
    );
  }

  /** Consulta el historial de turnos sin tocar el estado compartido. */
  getShiftsHistory(filters?: ShiftHistoryFilters): Observable<CashShiftDto[]> {
    let params = new HttpParams();
    if (filters?.branchId) params = params.set('branchId', filters.branchId);
    if (filters?.startDate) params = params.set('startDate', filters.startDate);
    if (filters?.endDate) params = params.set('endDate', filters.endDate);
    if (filters?.cashierId && filters.cashierId !== 'ALL') params = params.set('cashierId', filters.cashierId);
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.discrepancyType) params = params.set('discrepancyType', filters.discrepancyType);
    if (filters?.limit) params = params.set('limit', filters.limit.toString());
    return this.http.get<CashShiftDto[]>(`${this.baseUrl}/shifts/history`, { params });
  }

  /**
   * Turnos cerrados del usuario en sesión, del más reciente al más antiguo (TASK-1126).
   */
  getMyClosedShifts(page: number, size: number): Observable<{ items: CashShiftDto[]; total: number }> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http
      .get<{ content?: CashShiftDto[]; totalElements?: number; page?: { totalElements: number } }>(
        `${this.baseUrl}/shifts/mine`,
        { params }
      )
      .pipe(map((res) => ({ items: res.content ?? [], total: res.page?.totalElements ?? res.totalElements ?? 0 })));
  }

  /**
   * Obtiene la auditoría en profundidad de un turno con órdenes, gastos y devoluciones (ADR-0023).
   */
  getShiftAuditDetail(shiftId: string): Observable<ShiftAuditDetailDto> {
    return this.http.get<ShiftAuditDetailDto>(`${this.baseUrl}/shifts/${shiftId}/audit-detail`);
  }

  /**
   * Carga todos los turnos abiertos concurrentes en la sucursal (para monitoreo multi-cajero).
   */
  loadActiveShifts(branchId?: string): Observable<CashShiftDto[]> {
    const effectiveBranchId = branchId || this.authService.currentUser()?.branchId;
    if (!effectiveBranchId) {
      this.activeShifts.set([]);
      return of([]);
    }

    const params = new HttpParams().set('branchId', effectiveBranchId);
    return this.http.get<CashShiftDto[]>(`${this.baseUrl}/shifts/active`, { params }).pipe(
      tap((shifts) => this.activeShifts.set(shifts || [])),
      catchError(() => {
        this.activeShifts.set([]);
        return of([]);
      })
    );
  }

  /**
   * Carga las comandas y tickets de un turno en curso con filtros opcionales.
   */
  loadShiftOrders(
    shiftId?: string,
    cashierId?: string,
    paymentMethod?: string,
    branchId?: string
  ): Observable<OrderDto[]> {
    const effectiveBranchId = branchId || this.authService.currentUser()?.branchId;
    let params = new HttpParams();
    if (effectiveBranchId) {
      params = params.set('branchId', effectiveBranchId);
    }
    if (shiftId) {
      params = params.set('cashShiftId', shiftId);
    }
    if (cashierId && cashierId !== 'ALL') {
      params = params.set('cashierId', cashierId);
    }

    return this.http.get<OrderDto[]>('/api/v1/pos/orders', { params }).pipe(
      tap((orders) => {
        let filtered = orders || [];
        if (paymentMethod && paymentMethod !== 'ALL') {
          filtered = filtered.filter((o) => o.paymentMethod?.toUpperCase() === paymentMethod.toUpperCase());
        }
        this.shiftOrders.set(filtered);
      }),
      catchError(() => {
        this.shiftOrders.set([]);
        return of([]);
      })
    );
  }

  /**
   * Carga los gastos de caja chica con filtros opcionales.
   */
  loadExpenses(branchId?: string, status?: string): Observable<ExpenseDto[]> {
    this.isLoading.set(true);
    let params = new HttpParams();
    const effectiveBranchId = branchId || this.authService.currentUser()?.branchId;
    if (effectiveBranchId) {
      params = params.set('branchId', effectiveBranchId);
    }
    if (status && status !== 'ALL') {
      params = params.set('approvalStatus', status);
    }

    return this.http.get<ExpenseDto[]>(`${this.baseUrl}/expenses`, { params }).pipe(
      tap((data) => {
        this.expenses.set(data || []);
        this.isLoading.set(false);
      }),
      catchError(() => {
        this.isLoading.set(false);
        this.errorMessage.set('Error al cargar gastos.');
        return of([]);
      })
    );
  }

  /**
   * Registra un nuevo gasto de caja menor.
   */
  createExpense(request: CreateExpenseRequest): Observable<ExpenseDto> {
    this.isLoading.set(true);
    return this.http.post<ExpenseDto>(`${this.baseUrl}/expenses`, request).pipe(
      tap((created) => {
        this.expenses.update((list) => [created, ...list]);
        this.isLoading.set(false);
        this.errorMessage.set(null);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al registrar el gasto';
        this.errorMessage.set(msg);
        throw err;
      })
    );
  }

  /**
   * Aprueba o rechaza una solicitud de gasto menor.
   */
  approveExpense(expenseId: string, request: ExpenseApprovalRequest): Observable<ExpenseDto> {
    this.isLoading.set(true);
    return this.http.post<ExpenseDto>(`${this.baseUrl}/expenses/${expenseId}/approve`, request).pipe(
      tap((updated) => {
        this.expenses.update((list) => list.map((e) => (e.id === updated.id ? updated : e)));
        this.isLoading.set(false);
        this.errorMessage.set(null);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al procesar la aprobación del gasto';
        this.errorMessage.set(msg);
        throw err;
      })
    );
  }

  /**
   * Carga las solicitudes de autorización de turno (filtro por sucursal y estado).
   */
  loadAuthorizations(branchId?: string, status?: string): Observable<ShiftAuthorizationDto[]> {
    this.isLoading.set(true);
    let params = new HttpParams();
    const effectiveBranchId = branchId || this.authService.currentUser()?.branchId;
    if (effectiveBranchId) {
      params = params.set('branchId', effectiveBranchId);
    }
    if (status && status !== 'ALL') {
      params = params.set('status', status);
    }

    return this.http.get<ShiftAuthorizationDto[]>(`${this.baseUrl}/authorizations`, { params }).pipe(
      tap((list) => {
        this.authorizations.set(list || []);
        this.isLoading.set(false);
        this.errorMessage.set(null);
      }),
      catchError(() => {
        this.isLoading.set(false);
        this.errorMessage.set('Error al cargar autorizaciones de turno');
        return of([]);
      })
    );
  }

  /**
   * Crea una nueva solicitud de autorización remota de turno.
   */
  createAuthorization(request: CreateShiftAuthorizationRequest): Observable<ShiftAuthorizationDto> {
    this.isLoading.set(true);
    return this.http.post<ShiftAuthorizationDto>(`${this.baseUrl}/authorizations`, request).pipe(
      tap((created) => {
        this.authorizations.update((list) => [created, ...list]);
        this.isLoading.set(false);
        this.errorMessage.set(null);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al crear la solicitud de autorización';
        this.errorMessage.set(msg);
        throw err;
      })
    );
  }

  /**
   * Consulta el estado actualizado de una solicitud de autorización por ID.
   */
  getAuthorizationById(id: string): Observable<ShiftAuthorizationDto> {
    return this.http.get<ShiftAuthorizationDto>(`${this.baseUrl}/authorizations/${id}`);
  }

  /**
   * Valida in-situ el PIN numérico de un supervisor/admin.
   */
  validateSupervisorPin(request: ValidatePinRequest): Observable<ValidatePinResponse> {
    return this.http.post<ValidatePinResponse>(`${this.baseUrl}/authorizations/validate-pin`, request);
  }

  /** Indica si quien está en caja puede anular sin PIN; sin respuesta, se pide autorización. */
  selfAuthorization(branchId: string): Observable<boolean> {
    return this.http
      .get<{ selfAuthorizes: boolean }>(`${this.baseUrl}/authorizations/self-authorization`, { params: { branchId } })
      .pipe(
        map((response) => response.selfAuthorizes === true),
        catchError(() => of(false))
      );
  }

  /**
   * Aprueba una solicitud de autorización pendiente (canal SUPERVISOR).
   */
  approveAuthorization(id: string, notes?: string, refundSource?: string): Observable<ShiftAuthorizationDto> {
    return this.http.post<ShiftAuthorizationDto>(`${this.baseUrl}/authorizations/${id}/approve`, { notes, refundSource }).pipe(
      tap((updated) => {
        this.authorizations.update((list) => list.map((a) => (a.id === updated.id ? updated : a)));
      })
    );
  }

  /**
   * Aprueba una solicitud pendiente en el acto con el PIN del supervisor, sin cambiar de sesión (BUG-1104).
   */
  approveAuthorizationWithPin(
    id: string,
    pin: string,
    notes?: string,
    refundSource?: string
  ): Observable<ShiftAuthorizationDto> {
    return this.http
      .post<ShiftAuthorizationDto>(`${this.baseUrl}/authorizations/${id}/approve-with-pin`, { pin, notes, refundSource })
      .pipe(
        tap((updated) => {
          this.authorizations.update((list) => list.map((a) => (a.id === updated.id ? updated : a)));
        })
      );
  }

  /**
   * Rechaza una solicitud de autorización pendiente (canal SUPERVISOR).
   */
  rejectAuthorization(id: string, notes?: string): Observable<ShiftAuthorizationDto> {
    return this.http.post<ShiftAuthorizationDto>(`${this.baseUrl}/authorizations/${id}/reject`, { notes }).pipe(
      tap((updated) => {
        this.authorizations.update((list) => list.map((a) => (a.id === updated.id ? updated : a)));
      })
    );
  }

  /**
   * Lista las Jornadas Operativas de la sucursal junto a sus turnos asociados y totales consolidados (TASK-812).
   */
  loadServiceSessions(branchId?: string, limit = 20): Observable<ServiceSessionOverviewDto[]> {
    const effectiveBranchId = branchId || this.authService.currentUser()?.branchId;
    if (!effectiveBranchId) {
      this.serviceSessions.set([]);
      return of([]);
    }
    const params = new HttpParams()
      .set('branchId', effectiveBranchId)
      .set('limit', limit.toString());

    return this.http.get<ServiceSessionOverviewDto[]>(`${this.baseUrl}/service-sessions`, { params }).pipe(
      tap((sessions) => {
        this.serviceSessions.set(sessions || []);
        this.errorMessage.set(null);
      }),
      catchError(() => {
        this.serviceSessions.set([]);
        return of([]);
      })
    );
  }

  /**
   * Abre o actualiza la Jornada Operativa de la sucursal con Catálogo Completo o N listas/menús compatibles.
   */
  openServiceSession(request: ConfigureServiceSessionRequest): Observable<ServiceSessionOverviewDto> {
    this.isLoading.set(true);
    return this.http.post<ServiceSessionOverviewDto>(`${this.baseUrl}/service-sessions/open`, request).pipe(
      tap((overview) => {
        this.isLoading.set(false);
        this.errorMessage.set(null);
        this.serviceSessions.update((list) => [
          overview,
          ...list.filter((s) => s.session.id !== overview.session.id),
        ]);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al abrir la jornada de servicio';
        this.errorMessage.set(msg);
        throw err;
      })
    );
  }

  /**
   * Cierra una Jornada Operativa (valida cero turnos OPEN) y retorna el resumen consolidado de caja.
   */
  closeServiceSession(sessionId: string): Observable<ServiceSessionOverviewDto> {
    this.isLoading.set(true);
    return this.http.post<ServiceSessionOverviewDto>(`${this.baseUrl}/service-sessions/${sessionId}/close`, {}).pipe(
      tap((closedOverview) => {
        this.isLoading.set(false);
        this.errorMessage.set(null);
        this.serviceSessions.update((list) =>
          list.map((s) => (s.session.id === closedOverview.session.id ? closedOverview : s))
        );
      }),
      catchError((err) => {
        this.isLoading.set(false);
        const msg = err.error?.detail || err.error?.message || 'No se pudo cerrar la jornada operativa';
        this.errorMessage.set(msg);
        throw err;
      })
    );
  }

  private async syncActiveShiftToDexie(shift: CashShiftDto): Promise<void> {
    try {
      const entity: ActiveShiftEntity = {
        id: shift.id,
        branchId: shift.branchId,
        openedAt: shift.openedAt,
        status: shift.status,
        openedBy: shift.openedByName || shift.openedBy,
      };
      await this.localShiftRepo.saveActiveShift(entity);
    } catch {
      // Ignorar fallos de Dexie en entornos headless/SSR
    }
  }

  private async clearActiveShiftFromDexie(): Promise<void> {
    try {
      await this.localShiftRepo.clearActiveShift();
    } catch {
      // Ignorar fallos de Dexie en entornos headless/SSR
    }
  }
}
