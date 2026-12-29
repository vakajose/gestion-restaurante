import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AccessReportDto,
  AccessReportFilterParams,
  CoachCommissionsReportDto,
  InventoryLotReportDto,
  InventoryLotReportFilterParams,
  InventoryMovementReportDto,
  InventoryMovementReportFilterParams,
  StockReportDto,
  StockReportFilterParams,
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

  getStockReport(
    branchIdOrFilters?: string | StockReportFilterParams | null,
    lowStockOnly = false
  ): Observable<StockReportDto> {
    let params = new HttpParams();
    if (typeof branchIdOrFilters === 'object' && branchIdOrFilters !== null) {
      const f = branchIdOrFilters;
      if (f.branchId && !f.consolidated) params = params.set('branchId', f.branchId);
      if (f.categoryId) params = params.set('categoryId', f.categoryId);
      if (f.itemNature) params = params.set('itemNature', f.itemNature);
      params = params.set('lowStockOnly', String(Boolean(f.lowStockOnly)));
      if (f.consolidated) params = params.set('consolidated', 'true');
    } else {
      if (branchIdOrFilters) params = params.set('branchId', branchIdOrFilters);
      params = params.set('lowStockOnly', String(lowStockOnly));
    }
    return this.http.get<StockReportDto>(`${this.baseUrl}/stock`, { params });
  }

  getInventoryLotsReport(
    filters: InventoryLotReportFilterParams = {}
  ): Observable<InventoryLotReportDto> {
    let params = new HttpParams();
    if (filters.branchId) params = params.set('branchId', filters.branchId);
    if (filters.categoryId) params = params.set('categoryId', filters.categoryId);
    if (filters.itemNature) params = params.set('itemNature', filters.itemNature);
    if (filters.status) params = params.set('status', filters.status);
    if (filters.expiringWithinDays !== undefined && filters.expiringWithinDays !== null) {
      params = params.set('expiringWithinDays', String(filters.expiringWithinDays));
    }
    if (filters.expiredOnly) params = params.set('expiredOnly', 'true');
    return this.http.get<InventoryLotReportDto>(`${this.baseUrl}/inventory-lots`, { params });
  }

  getInventoryMovementsReport(
    filters: InventoryMovementReportFilterParams = {}
  ): Observable<InventoryMovementReportDto> {
    let params = new HttpParams();
    if (filters.branchId) params = params.set('branchId', filters.branchId);
    if (filters.from) params = params.set('from', filters.from);
    if (filters.to) params = params.set('to', filters.to);
    if (filters.categoryId) params = params.set('categoryId', filters.categoryId);
    if (filters.itemNature) params = params.set('itemNature', filters.itemNature);
    if (filters.movementType) params = params.set('movementType', filters.movementType);
    if (filters.movementReason) params = params.set('movementReason', filters.movementReason);
    return this.http.get<InventoryMovementReportDto>(`${this.baseUrl}/inventory-movements`, { params });
  }
}
