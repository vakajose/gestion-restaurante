import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CreateSettlementBatchRequest,
  SettlementStatus,
  StaffCompensationPolicyDto,
  StaffEvaluationSnapshotDto,
  StaffSettlementBatchDto,
  UpdateSettlementDraftRequest,
  UpsertCompensationPolicyRequest,
} from '../models/compensation.models';

@Injectable({
  providedIn: 'root',
})
export class CompensationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/compensation';

  listPolicies(staffMemberId?: string | null): Observable<StaffCompensationPolicyDto[]> {
    let params = new HttpParams();
    if (staffMemberId) params = params.set('staffMemberId', staffMemberId);
    return this.http.get<StaffCompensationPolicyDto[]>(`${this.baseUrl}/policies`, { params });
  }

  upsertPolicy(request: UpsertCompensationPolicyRequest): Observable<StaffCompensationPolicyDto> {
    return this.http.post<StaffCompensationPolicyDto>(`${this.baseUrl}/policies`, request);
  }

  evaluateStaff(filters: {
    branchId?: string | null;
    staffMemberId: string;
    from: string;
    to: string;
    disciplineId?: string | null;
  }): Observable<StaffEvaluationSnapshotDto> {
    let params = new HttpParams()
      .set('staffMemberId', filters.staffMemberId)
      .set('from', filters.from)
      .set('to', filters.to);
    if (filters.branchId) params = params.set('branchId', filters.branchId);
    if (filters.disciplineId) params = params.set('disciplineId', filters.disciplineId);
    return this.http.get<StaffEvaluationSnapshotDto>(`${this.baseUrl}/evaluate`, { params });
  }

  listSettlements(filters?: {
    branchId?: string | null;
    staffMemberId?: string | null;
    status?: SettlementStatus | '' | null;
    from?: string | null;
    to?: string | null;
  }): Observable<StaffSettlementBatchDto[]> {
    let params = new HttpParams();
    if (filters?.branchId) params = params.set('branchId', filters.branchId);
    if (filters?.staffMemberId) params = params.set('staffMemberId', filters.staffMemberId);
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.from) params = params.set('from', filters.from);
    if (filters?.to) params = params.set('to', filters.to);
    return this.http.get<StaffSettlementBatchDto[]>(`${this.baseUrl}/settlements`, { params });
  }

  createSettlementBatch(request: CreateSettlementBatchRequest): Observable<StaffSettlementBatchDto> {
    return this.http.post<StaffSettlementBatchDto>(`${this.baseUrl}/settlements`, request);
  }

  updateSettlementDraft(
    batchId: string,
    request: UpdateSettlementDraftRequest
  ): Observable<StaffSettlementBatchDto> {
    return this.http.put<StaffSettlementBatchDto>(`${this.baseUrl}/settlements/${batchId}`, request);
  }

  approveSettlement(batchId: string): Observable<StaffSettlementBatchDto> {
    return this.http.patch<StaffSettlementBatchDto>(`${this.baseUrl}/settlements/${batchId}/approve`, {});
  }

  paySettlement(batchId: string): Observable<StaffSettlementBatchDto> {
    return this.http.patch<StaffSettlementBatchDto>(`${this.baseUrl}/settlements/${batchId}/pay`, {});
  }

  voidSettlement(batchId: string): Observable<StaffSettlementBatchDto> {
    return this.http.patch<StaffSettlementBatchDto>(`${this.baseUrl}/settlements/${batchId}/void`, {});
  }
}
