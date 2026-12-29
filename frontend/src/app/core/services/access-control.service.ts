import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Observable, firstValueFrom } from 'rxjs';
import {
  AccessCredentialDto,
  AttendanceLogPageResponse,
  CheckInCredentialType,
  CheckInRequest,
  CheckInResultDto,
  OfflineCheckInBatchRequest,
  OfflineCheckInSyncResultDto,
} from '../models/gym.models';
import { AuthService } from './auth.service';
import { BranchContextService } from './branch-context.service';
import { LocalAttendanceRepository } from '../repositories/local-attendance.repository';
import { LocalCustomerRepository } from '../repositories/local-customer.repository';

@Injectable({
  providedIn: 'root',
})
export class AccessControlService {
  private readonly http = inject(HttpClient);
  private readonly authService = inject(AuthService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly attendanceRepo = inject(LocalAttendanceRepository);
  private readonly customerRepo = inject(LocalCustomerRepository);

  readonly pendingSyncCount = signal<number>(0);

  getCustomerCredentials(customerId: string): Observable<AccessCredentialDto[]> {
    return this.http.get<AccessCredentialDto[]>(`/api/v1/access/credentials/customer/${customerId}`);
  }

  regenerateQr(customerId: string): Observable<AccessCredentialDto> {
    return this.http.post<AccessCredentialDto>(
      `/api/v1/access/credentials/customer/${customerId}/qr/regenerate`,
      {}
    );
  }

  checkIn(request: CheckInRequest): Observable<CheckInResultDto> {
    return this.http.post<CheckInResultDto>('/api/v1/access/check-in', request);
  }

  listLogs(params?: {
    branchId?: string;
    customerId?: string;
    from?: string;
    page?: number;
    size?: number;
  }): Observable<AttendanceLogPageResponse> {
    let httpParams = new HttpParams();
    if (params?.branchId) {
      httpParams = httpParams.set('branchId', params.branchId);
    }
    if (params?.customerId) {
      httpParams = httpParams.set('customerId', params.customerId);
    }
    if (params?.from) {
      httpParams = httpParams.set('from', params.from);
    }
    if (params?.page != null) {
      httpParams = httpParams.set('page', String(params.page));
    }
    if (params?.size != null) {
      httpParams = httpParams.set('size', String(params.size));
    }
    return this.http.get<AttendanceLogPageResponse>('/api/v1/access/logs', { params: httpParams });
  }

  getTodayGrantedCount(branchId?: string): Observable<{ count: number }> {
    const params = branchId ? new HttpParams().set('branchId', branchId) : undefined;
    return this.http.get<{ count: number }>('/api/v1/access/logs/today-count', { params });
  }

  /**
   * Ejecuta check-in online y, si hay caída de red/servidor, aplica contingencia offline
   * idempotente guardando la marcación en Dexie.js con decisión OFFLINE_OPTIMISTIC.
   */
  async checkInWithOfflineFallback(
    credentialType: CheckInCredentialType,
    credentialValue: string,
    branchIdOverride?: string
  ): Promise<CheckInResultDto> {
    const trimmedValue = credentialValue.trim();
    const user = this.authService.currentUser();
    const tenantId = user?.tenantId ?? '';
    const branchId =
      branchIdOverride ||
      this.branchContextService.activeBranchId() ||
      user?.branchId ||
      '';
    const clientEventId = this.generateUuid();
    const payload: CheckInRequest = {
      branchId: branchId || null,
      credentialType,
      credentialValue: trimmedValue,
      clientEventId,
    };

    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      return await this.enqueueOfflineOptimistic(tenantId, branchId, credentialType, trimmedValue, clientEventId);
    }

    try {
      return await firstValueFrom(this.checkIn(payload));
    } catch (err) {
      if (this.isTransientOfflineError(err)) {
        return await this.enqueueOfflineOptimistic(tenantId, branchId, credentialType, trimmedValue, clientEventId);
      }
      throw err;
    }
  }

  async refreshPendingCount(): Promise<number> {
    const user = this.authService.currentUser();
    const tenantId = user?.tenantId ?? '';
    if (!tenantId) {
      this.pendingSyncCount.set(0);
      return 0;
    }
    const branchId = this.branchContextService.activeBranchId() || undefined;
    const count = await this.attendanceRepo.getPendingCount(tenantId, branchId);
    this.pendingSyncCount.set(count);
    return count;
  }

  async syncPendingAttendance(): Promise<OfflineCheckInSyncResultDto> {
    const tenantId = this.authService.currentUser()?.tenantId ?? '';
    if (!tenantId) {
      return { totalReceived: 0, totalProcessed: 0, syncedResults: [] };
    }

    const pending = await this.attendanceRepo.getPending(tenantId);
    if (pending.length === 0) {
      this.pendingSyncCount.set(0);
      return { totalReceived: 0, totalProcessed: 0, syncedResults: [] };
    }

    const request: OfflineCheckInBatchRequest = {
      events: pending.map((item) => ({
        clientEventId: item.clientEventId,
        branchId: item.branchId || null,
        customerId: item.customerId ?? null,
        credentialType: item.credentialType,
        credentialValue: item.credentialValue,
        checkedInAt: item.checkedInAt,
      })),
    };

    const result = await firstValueFrom(
      this.http.post<OfflineCheckInSyncResultDto>('/api/v1/access/check-in/sync-offline', request)
    );

    for (let i = 0; i < pending.length; i++) {
      const localId = pending[i].localId;
      if (localId != null) {
        const syncedDecision = result.syncedResults[i]?.decision ?? 'OFFLINE_OPTIMISTIC';
        await this.attendanceRepo.markStatus(localId, 'SYNCED', syncedDecision, null);
      }
    }

    await this.refreshPendingCount();
    return result;
  }

  private async enqueueOfflineOptimistic(
    tenantId: string,
    branchId: string,
    credentialType: CheckInCredentialType,
    credentialValue: string,
    clientEventId: string
  ): Promise<CheckInResultDto> {
    const matchedCustomer =
      credentialType === 'CI' && tenantId
        ? await this.customerRepo.findByDocumentNumber(tenantId, credentialValue)
        : undefined;
    const checkedInAt = new Date().toISOString();

    await this.attendanceRepo.enqueuePending({
      clientEventId,
      tenantId,
      branchId,
      customerId: matchedCustomer?.id ?? null,
      credentialType: 'OFFLINE_SYNC',
      credentialValue,
      checkedInAt,
      syncStatus: 'PENDING',
    });
    await this.refreshPendingCount();

    return {
      logId: null,
      decision: 'OFFLINE_OPTIMISTIC',
      decisionLabel: 'Contingencia Offline',
      denialReason: null,
      denialReasonLabel: null,
      message: 'Sin conexión: asistencia guardada localmente para conciliación automática.',
      customerId: matchedCustomer?.id ?? null,
      customerName: matchedCustomer?.fullName ?? `Credencial ${credentialValue}`,
      customerPhotoUrl: matchedCustomer?.photoUrl ?? null,
      subscriptionId: null,
      planName: 'Validación diferida (Offline)',
      daysRemaining: 0,
      remainingSessions: null,
      expiringSoon: false,
      checkedInAt,
    };
  }

  private isTransientOfflineError(err: unknown): boolean {
    if (err instanceof HttpErrorResponse) {
      return err.status === 0 || err.status >= 502;
    }
    return false;
  }

  private generateUuid(): string {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
      return crypto.randomUUID();
    }
    return `offline-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
  }
}
