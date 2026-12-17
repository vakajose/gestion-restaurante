import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AccessReportDto,
  AccessReportFilterParams,
  CoachCommissionsReportDto,
  StockReportDto,
} from '../models/reports.models';

@Injectable({
  providedIn: 'root',
})
export class ReportsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/reports';

  getAccessReport(
    branchId?: string | null,
    from?: string | null,
    to?: string | null,
    filters?: AccessReportFilterParams | null
  ): Observable<AccessReportDto> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    if (filters?.customerId) params = params.set('customerId', filters.customerId);
    if (filters?.fromHour !== undefined && filters?.fromHour !== null) {
      params = params.set('fromHour', String(filters.fromHour));
    }
    if (filters?.toHour !== undefined && filters?.toHour !== null) {
      params = params.set('toHour', String(filters.toHour));
    }
    if (filters?.decision) params = params.set('decision', filters.decision);
    return this.http.get<AccessReportDto>(`${this.baseUrl}/access`, { params });
  }

  getCoachCommissionsReport(
    branchId?: string | null,
    coachId?: string | null,
    from?: string | null,
    to?: string | null
  ): Observable<CoachCommissionsReportDto> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    if (coachId) params = params.set('coachId', coachId);
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<CoachCommissionsReportDto>(`${this.baseUrl}/coach-commissions`, { params });
  }

  getStockReport(branchId?: string | null, lowStockOnly = false): Observable<StockReportDto> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    params = params.set('lowStockOnly', String(lowStockOnly));
    return this.http.get<StockReportDto>(`${this.baseUrl}/stock`, { params });
  }
}
