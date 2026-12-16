import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { LifecycleAction, LifecycleImpactDto } from '../models/lifecycle.models';
import {
  CoachCommissionEntryDto,
  CoachDto,
  CoachSettlementSummaryDto,
  CoachStatus,
  CommissionSettlementStatus,
  CreateCoachRequest,
  RecordCoachCommissionRequest,
  SettleCommissionsRequest,
  UpdateCoachRequest,
} from '../models/coaches.models';

@Injectable({
  providedIn: 'root',
})
export class CoachesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/coaches';

  listCoaches(branchId?: string | null, status?: CoachStatus | ''): Observable<CoachDto[]> {
    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<CoachDto[]>(this.baseUrl, { params });
  }

  createCoach(request: CreateCoachRequest): Observable<CoachDto> {
    return this.http.post<CoachDto>(this.baseUrl, request);
  }

  updateCoach(coachId: string, request: UpdateCoachRequest): Observable<CoachDto> {
    return this.http.put<CoachDto>(`${this.baseUrl}/${coachId}`, request);
  }

  updateStatus(coachId: string, status: CoachStatus): Observable<CoachDto> {
    return this.http.patch<CoachDto>(`${this.baseUrl}/${coachId}/status`, { status });
  }

  getCoachLifecycleImpact(coachId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/${coachId}/lifecycle-impact`, { params });
  }

  deleteCoach(coachId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${coachId}`);
  }

  listCommissions(filters?: {
    branchId?: string | null;
    coachId?: string | null;
    status?: CommissionSettlementStatus | '' | null;
    from?: string | null;
    to?: string | null;
  }): Observable<CoachCommissionEntryDto[]> {
    let params = new HttpParams();
    if (filters?.branchId) params = params.set('branchId', filters.branchId);
    if (filters?.coachId) params = params.set('coachId', filters.coachId);
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.from) params = params.set('from', filters.from);
    if (filters?.to) params = params.set('to', filters.to);
    return this.http.get<CoachCommissionEntryDto[]>(`${this.baseUrl}/commissions`, { params });
  }

  recordCommission(request: RecordCoachCommissionRequest): Observable<CoachCommissionEntryDto> {
    return this.http.post<CoachCommissionEntryDto>(`${this.baseUrl}/commissions`, request);
  }

  settleCommissions(request: SettleCommissionsRequest): Observable<CoachCommissionEntryDto[]> {
    return this.http.post<CoachCommissionEntryDto[]>(`${this.baseUrl}/commissions/settle`, request);
  }

  voidCommission(entryId: string): Observable<CoachCommissionEntryDto> {
    return this.http.patch<CoachCommissionEntryDto>(`${this.baseUrl}/commissions/${entryId}/void`, {});
  }

  getSettlementSummary(filters?: {
    branchId?: string | null;
    coachId?: string | null;
    from?: string | null;
    to?: string | null;
  }): Observable<CoachSettlementSummaryDto[]> {
    let params = new HttpParams();
    if (filters?.branchId) params = params.set('branchId', filters.branchId);
    if (filters?.coachId) params = params.set('coachId', filters.coachId);
    if (filters?.from) params = params.set('from', filters.from);
    if (filters?.to) params = params.set('to', filters.to);
    return this.http.get<CoachSettlementSummaryDto[]>(`${this.baseUrl}/settlements/summary`, { params });
  }
}
