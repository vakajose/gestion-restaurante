import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { LifecycleAction, LifecycleImpactDto } from '../models/lifecycle.models';
import {
  CreateStaffMemberRequest,
  EngagementType,
  StaffCategory,
  StaffMemberDto,
  StaffStatus,
  UpdateStaffMemberRequest,
} from '../models/staff.models';

@Injectable({
  providedIn: 'root',
})
export class StaffService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/staff';

  listStaff(filters?: {
    branchId?: string | null;
    status?: StaffStatus | '' | null;
    category?: StaffCategory | '' | null;
    engagementType?: EngagementType | '' | null;
  }): Observable<StaffMemberDto[]> {
    let params = new HttpParams();
    if (filters?.branchId) params = params.set('branchId', filters.branchId);
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.category) params = params.set('category', filters.category);
    if (filters?.engagementType) params = params.set('engagementType', filters.engagementType);
    return this.http.get<StaffMemberDto[]>(this.baseUrl, { params });
  }

  createStaffMember(request: CreateStaffMemberRequest): Observable<StaffMemberDto> {
    return this.http.post<StaffMemberDto>(this.baseUrl, request);
  }

  updateStaffMember(staffMemberId: string, request: UpdateStaffMemberRequest): Observable<StaffMemberDto> {
    return this.http.put<StaffMemberDto>(`${this.baseUrl}/${staffMemberId}`, request);
  }

  updateStatus(staffMemberId: string, status: StaffStatus): Observable<StaffMemberDto> {
    return this.http.patch<StaffMemberDto>(`${this.baseUrl}/${staffMemberId}/status`, { status });
  }

  getLifecycleImpact(staffMemberId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/${staffMemberId}/lifecycle-impact`, { params });
  }

  archiveStaffMember(staffMemberId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${staffMemberId}`);
  }
}
