import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { StockTransferRequest, StoredProductDto, WarehouseDto, WarehouseType } from '../models/warehouse.models';

/** Almacenes y mostradores de una sucursal (ADR-0045 §4). */
@Injectable({ providedIn: 'root' })
export class WarehouseService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/inventory/warehouses';

  list(branchId: string): Observable<WarehouseDto[]> {
    return this.http.get<WarehouseDto[]>(this.baseUrl, { params: this.ofBranch(branchId) });
  }

  create(branchId: string, name: string, type: WarehouseType): Observable<WarehouseDto> {
    return this.http.post<WarehouseDto>(this.baseUrl, { name, type }, { params: this.ofBranch(branchId) });
  }

  update(id: string, name: string, active: boolean): Observable<WarehouseDto> {
    return this.http.put<WarehouseDto>(`${this.baseUrl}/${id}`, { name, active });
  }

  stock(id: string): Observable<StoredProductDto[]> {
    return this.http.get<StoredProductDto[]>(`${this.baseUrl}/${id}/stock`);
  }

  transfer(request: StockTransferRequest): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/transfers`, request);
  }

  private ofBranch(branchId: string): HttpParams {
    return new HttpParams().set('branchId', branchId);
  }
}
