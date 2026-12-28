import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AssignStaffPolicyRequest,
  CompensationPolicyDto,
  CreateCompensationPolicyRequest,
  CreateSettlementBatchRequest,
  SettlementStatus,
  StaffCompensationPolicyDto,
  StaffEvaluationSnapshotDto,
  StaffPolicyAssignmentDto,
  StaffSettlementBatchDto,
  UpdateCompensationPolicyRequest,
  UpdateSettlementDraftRequest,
  UpsertCompensationPolicyRequest,
} from '../models/compensation.models';

@Injectable({
  providedIn: 'root',
})
export class CompensationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/compensation';

  // ==================== Catálogo Reutilizable de Políticas ====================

  listCatalogPolicies(activeOnly = false): Observable<CompensationPolicyDto[]> {
    const params = new HttpParams().set('activeOnly', String(activeOnly));
    return this.http.get<CompensationPolicyDto[]>(`${this.baseUrl}/policies/catalog`, { params });
  }

  createCatalogPolicy(request: CreateCompensationPolicyRequest): Observable<CompensationPolicyDto> {
    return this.http.post<CompensationPolicyDto>(`${this.baseUrl}/policies/catalog`, request);
  }

  updateCatalogPolicy(
    policyId: string,
    request: UpdateCompensationPolicyRequest
  ): Observable<CompensationPolicyDto> {
    return this.http.put<CompensationPolicyDto>(`${this.baseUrl}/policies/catalog/${policyId}`, request);
  }

  updateCatalogPolicyStatus(policyId: string, active: boolean): Observable<CompensationPolicyDto> {
    return this.http.patch<CompensationPolicyDto>(`${this.baseUrl}/policies/catalog/${policyId}/status`, { active });
  }

  deleteCatalogPolicy(policyId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/policies/catalog/${policyId}`);
  }

  // ==================== Asignaciones Históricas por Colaborador ====================

  listAssignments(staffMemberId?: string | null, includeHistory = false): Observable<StaffPolicyAssignmentDto[]> {
    let params = new HttpParams().set('includeHistory', String(includeHistory));
    if (staffMemberId) params = params.set('staffMemberId', staffMemberId);
    return this.http.get<StaffPolicyAssignmentDto[]>(`${this.baseUrl}/assignments`, { params });
  }

  assignPolicy(request: AssignStaffPolicyRequest): Observable<StaffPolicyAssignmentDto> {
    return this.http.post<StaffPolicyAssignmentDto>(`${this.baseUrl}/assignments`, request);
  }

  endAssignment(assignmentId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/assignments/${assignmentId}`);
  }

  // ==================== Compatibilidad Legacy ====================

  listPolicies(staffMemberId?: string | null): Observable<StaffCompensationPolicyDto[]> {
    let params = new HttpParams();
    if (staffMemberId) params = params.set('staffMemberId', staffMemberId);
    return this.http.get<StaffCompensationPolicyDto[]>(`${this.baseUrl}/policies`, { params });
  }

  upsertPolicy(request: UpsertCompensationPolicyRequest): Observable<StaffCompensationPolicyDto> {
    return this.http.post<StaffCompensationPolicyDto>(`${this.baseUrl}/policies`, request);
  }

  // ==================== Evaluación y Liquidaciones ====================

  evaluateStaff(filters: {
    branchId?: string | null;
    staffMemberId: string;
    from: string;
    to: string;
    disciplineId?: string | null;
    timeRangeLabel?: string | null;
  }): Observable<StaffEvaluationSnapshotDto> {
    let params = new HttpParams()
      .set('staffMemberId', filters.staffMemberId)
      .set('from', filters.from)
      .set('to', filters.to);
    if (filters.branchId) params = params.set('branchId', filters.branchId);
    if (filters.disciplineId) params = params.set('disciplineId', filters.disciplineId);
    if (filters.timeRangeLabel) params = params.set('timeRangeLabel', filters.timeRangeLabel);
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

  getSettlementBatch(batchId: string): Observable<StaffSettlementBatchDto> {
    return this.http.get<StaffSettlementBatchDto>(`${this.baseUrl}/settlements/${batchId}`);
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
