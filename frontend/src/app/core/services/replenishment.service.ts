import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ReplenishmentConfigDto, ReplenishmentPreviewDto, ReplenishmentRunDto } from '../models/replenishment.models';

/** Reposición del mostrador al abrir la jornada (ADR-0045 §4.5). */
@Injectable({ providedIn: 'root' })
export class ReplenishmentService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/inventory/replenishment';

  preview(branchId: string): Observable<ReplenishmentPreviewDto> {
    return this.http.get<ReplenishmentPreviewDto>(`${this.baseUrl}/preview`, {
      params: new HttpParams().set('branchId', branchId),
    });
  }

  run(sessionId: string): Observable<ReplenishmentRunDto> {
    return this.http.get<ReplenishmentRunDto>(`${this.baseUrl}/sessions/${sessionId}`);
  }

  /** `skip` deja anotado que se continuó sin reponer. */
  decide(sessionId: string, branchId: string, skip: boolean): Observable<ReplenishmentRunDto> {
    return this.http.post<ReplenishmentRunDto>(`${this.baseUrl}/sessions/${sessionId}`, { branchId, skip });
  }

  config(counterId: string): Observable<ReplenishmentConfigDto> {
    return this.http.get<ReplenishmentConfigDto>(`${this.baseUrl}/config`, {
      params: new HttpParams().set('counterId', counterId),
    });
  }

  saveConfig(counterId: string, lines: { itemId: string; target: number }[]): Observable<ReplenishmentConfigDto> {
    return this.http.put<ReplenishmentConfigDto>(`${this.baseUrl}/config`, { counterId, lines });
  }
}
