import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  LifecycleEntityType,
  RecycleBinItemDto,
  RecycleBinModule,
  RecycleBinRestoreResponse,
} from '../models/lifecycle.models';

export interface RecycleBinFilter {
  module?: RecycleBinModule | '';
  entityType?: LifecycleEntityType | '';
  q?: string;
}

@Injectable({
  providedIn: 'root',
})
export class RecycleBinService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/company/recycle-bin';

  getItems(filter?: RecycleBinFilter): Observable<RecycleBinItemDto[]> {
    let params = new HttpParams();
    if (filter?.module) {
      params = params.set('module', filter.module);
    }
    if (filter?.entityType) {
      params = params.set('entityType', filter.entityType);
    }
    const query = filter?.q?.trim();
    if (query) {
      params = params.set('q', query);
    }
    return this.http.get<RecycleBinItemDto[]>(this.baseUrl, { params });
  }

  restoreItem(entityType: LifecycleEntityType, id: string): Observable<RecycleBinRestoreResponse> {
    return this.http.post<RecycleBinRestoreResponse>(`${this.baseUrl}/${entityType}/${id}/restore`, {});
  }
}
