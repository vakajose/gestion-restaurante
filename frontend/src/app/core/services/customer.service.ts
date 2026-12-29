import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../models/lifecycle.models';
import {
  CreateCustomerRequest,
  CustomerDirectoryItemDto,
  CustomerDto,
  CustomerPageResponse,
  CustomerStatus,
  UpdateCustomerRequest,
} from '../models/gym.models';
import { AuthService } from './auth.service';
import { LocalCustomerRepository } from '../repositories/local-customer.repository';

@Injectable({
  providedIn: 'root',
})
export class CustomerService {
  private readonly http = inject(HttpClient);
  private readonly authService = inject(AuthService);
  private readonly localCustomerRepo = inject(LocalCustomerRepository);

  readonly directory = signal<CustomerDirectoryItemDto[]>([]);

  listCustomers(params?: {
    q?: string;
    status?: CustomerStatus | '';
    branchId?: string;
    page?: number;
    size?: number;
  }): Observable<CustomerPageResponse> {
    let httpParams = new HttpParams();
    if (params?.q?.trim()) {
      httpParams = httpParams.set('q', params.q.trim());
    }
    if (params?.status) {
      httpParams = httpParams.set('status', params.status);
    }
    if (params?.branchId) {
      httpParams = httpParams.set('branchId', params.branchId);
    }
    if (params?.page != null) {
      httpParams = httpParams.set('page', String(params.page));
    }
    if (params?.size != null) {
      httpParams = httpParams.set('size', String(params.size));
    }
    return this.http.get<CustomerPageResponse>('/api/v1/customers', { params: httpParams });
  }

  loadDirectory(): Observable<CustomerDirectoryItemDto[]> {
    return this.http.get<CustomerDirectoryItemDto[]>('/api/v1/customers/directory').pipe(
      tap((items) => {
        this.directory.set(items ?? []);
        const tenantId = this.authService.currentUser()?.tenantId;
        if (tenantId) {
          void this.localCustomerRepo.saveDirectory(items ?? [], tenantId);
        }
      })
    );
  }

  getCustomer(customerId: string): Observable<CustomerDto> {
    return this.http.get<CustomerDto>(`/api/v1/customers/${customerId}`);
  }

  createCustomer(request: CreateCustomerRequest): Observable<CustomerDto> {
    return this.http.post<CustomerDto>('/api/v1/customers', request).pipe(
      tap((created) => {
        this.upsertCachedItem(created);
      })
    );
  }

  updateCustomer(customerId: string, request: UpdateCustomerRequest): Observable<CustomerDto> {
    return this.http.put<CustomerDto>(`/api/v1/customers/${customerId}`, request).pipe(
      tap((updated) => {
        this.upsertCachedItem(updated);
      })
    );
  }

  updateStatus(customerId: string, status: CustomerStatus): Observable<CustomerDto> {
    return this.http
      .patch<CustomerDto>(`/api/v1/customers/${customerId}/status`, { status })
      .pipe(tap((updated) => this.upsertCachedItem(updated)));
  }

  getCustomerLifecycleImpact(customerId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`/api/v1/customers/${customerId}/lifecycle-impact`, { params });
  }

  deleteCustomer(customerId: string, execution?: LifecycleExecutionRequest | null): Observable<void> {
    return this.http
      .delete<void>(`/api/v1/customers/${customerId}`, execution ? { body: execution } : undefined)
      .pipe(
        tap(() => {
          this.directory.update((list) => list.filter((c) => c.id !== customerId));
        })
      );
  }

  uploadPhoto(customerId: string, file: File): Observable<CustomerDto> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http
      .post<CustomerDto>(`/api/v1/customers/${customerId}/photo`, formData)
      .pipe(tap((updated) => this.upsertCachedItem(updated)));
  }

  async searchOfflineDirectory(query: string): Promise<CustomerDirectoryItemDto[]> {
    const tenantId = this.authService.currentUser()?.tenantId;
    if (!tenantId) {
      return [];
    }
    return await this.localCustomerRepo.searchCached(tenantId, query);
  }

  private upsertCachedItem(dto: CustomerDto): void {
    const directoryItem: CustomerDirectoryItemDto = {
      id: dto.id,
      homeBranchId: dto.homeBranchId ?? null,
      documentType: dto.documentType,
      documentNumber: dto.documentNumber ?? null,
      fullName: dto.fullName,
      phone: dto.phone ?? null,
      photoUrl: dto.photoUrl ?? null,
      status: dto.status,
    };
    this.directory.update((prev) => {
      const idx = prev.findIndex((c) => c.id === dto.id);
      if (idx === -1) {
        return [directoryItem, ...prev];
      }
      const next = [...prev];
      next[idx] = directoryItem;
      return next;
    });
    const tenantId = dto.tenantId || this.authService.currentUser()?.tenantId;
    if (tenantId) {
      void this.localCustomerRepo.upsertCustomer(directoryItem, tenantId);
    }
  }
}
