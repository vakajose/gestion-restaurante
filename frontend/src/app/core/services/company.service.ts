import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import {
  TenantDto,
  BranchDto,
  UpdateCompanyRequest,
  CreateBranchRequest,
  UpdateBranchRequest,
} from '../models/company.models';
import { LifecycleImpactDto } from '../models/lifecycle.models';

@Injectable({
  providedIn: 'root',
})
export class CompanyService {
  private readonly http = inject(HttpClient);

  readonly currentCompany = signal<TenantDto | null>(null);

  getCompany(): Observable<TenantDto> {
    return this.http.get<TenantDto>('/api/v1/company').pipe(
      tap((tenant) => this.currentCompany.set(tenant))
    );
  }

  updateCompany(request: UpdateCompanyRequest): Observable<TenantDto> {
    return this.http.put<TenantDto>('/api/v1/company', request).pipe(
      tap((tenant) => this.currentCompany.set(tenant))
    );
  }

  clearCompany(): void {
    this.currentCompany.set(null);
  }

  getBranches(): Observable<BranchDto[]> {
    return this.http.get<BranchDto[]>('/api/v1/branches');
  }

  getBranchById(id: string): Observable<BranchDto> {
    return this.http.get<BranchDto>(`/api/v1/branches/${id}`);
  }

  createBranch(request: CreateBranchRequest): Observable<BranchDto> {
    return this.http.post<BranchDto>('/api/v1/branches', request);
  }

  updateBranch(id: string, request: UpdateBranchRequest): Observable<BranchDto> {
    return this.http.put<BranchDto>(`/api/v1/branches/${id}`, request);
  }

  getBranchLifecycleImpact(id: string): Observable<LifecycleImpactDto> {
    return this.http.get<LifecycleImpactDto>(`/api/v1/branches/${id}/lifecycle-impact`);
  }

  toggleBranchStatus(id: string, isActive: boolean): Observable<BranchDto> {
    return this.http.patch<BranchDto>(`/api/v1/branches/${id}/status`, { isActive });
  }
}
