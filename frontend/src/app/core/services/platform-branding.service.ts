import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Title } from '@angular/platform-browser';
import { Observable, catchError, map, of, tap } from 'rxjs';

export const DEFAULT_PLATFORM_BRAND_NAME = 'Tecton';

export interface PlatformBrandingResponse {
  brandName: string;
}

@Injectable({
  providedIn: 'root',
})
export class PlatformBrandingService {
  private readonly http = inject(HttpClient);
  private readonly titleService = inject(Title);

  private readonly _brandName = signal<string>(DEFAULT_PLATFORM_BRAND_NAME);
  readonly brandName = this._brandName.asReadonly();

  constructor() {
    this.titleService.setTitle(DEFAULT_PLATFORM_BRAND_NAME);
  }

  loadBranding(): Observable<string> {
    const headers = new HttpHeaders({ 'X-Skip-Error-Toast': 'true' });

    return this.http
      .get<PlatformBrandingResponse>('/api/v1/public/platform/branding', { headers })
      .pipe(
        map((response) => {
          const normalized = response?.brandName?.trim();
          return normalized && normalized.length > 0
            ? normalized
            : DEFAULT_PLATFORM_BRAND_NAME;
        }),
        catchError(() => of(DEFAULT_PLATFORM_BRAND_NAME)),
        tap((resolvedName) => {
          this._brandName.set(resolvedName);
          this.titleService.setTitle(resolvedName);
        })
      );
  }
}
