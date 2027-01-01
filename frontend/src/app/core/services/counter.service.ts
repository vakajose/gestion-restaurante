import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CounterCountDto, CounterEntryRequest } from '../models/counter.models';

/** Conteo del mostrador de un turno. Necesita conexión, como el resto del cierre. */
@Injectable({ providedIn: 'root' })
export class CounterService {
  private readonly http = inject(HttpClient);

  get(shiftId: string): Observable<CounterCountDto> {
    return this.http.get<CounterCountDto>(this.url(shiftId));
  }

  verify(shiftId: string, lines: CounterEntryRequest[]): Observable<CounterCountDto> {
    return this.http.put<CounterCountDto>(`${this.url(shiftId)}/verification`, { lines });
  }

  saveCount(shiftId: string, lines: CounterEntryRequest[]): Observable<CounterCountDto> {
    return this.http.put<CounterCountDto>(`${this.url(shiftId)}/count`, { lines });
  }

  private url(shiftId: string): string {
    return `/api/v1/inventory/counter-counts/${shiftId}`;
  }
}
