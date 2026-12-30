import { Injectable, PLATFORM_ID, inject, signal, computed } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient, HttpHeaders, HttpParams, HttpResponse } from '@angular/common/http';
import { BehaviorSubject, Observable, tap, catchError, of, map } from 'rxjs';
import {
  ParameterCategory,
  ParameterScope,
  SystemParameterDto,
  UpdateParameterRequest,
} from '../models/configuration.model';

export const SESSION_INACTIVITY_TIMEOUT_PARAM_KEY = 'security.session_inactivity_timeout_minutes';
export const COMPANY_DEFAULT_THEME_PARAM_KEY = 'company.default_theme';
export const DEFAULT_SESSION_INACTIVITY_TIMEOUT_MINUTES = 15;
export const SESSION_TIMEOUT_CACHE_PREFIX = 'session_inactivity_timeout_';

@Injectable({
  providedIn: 'root',
})
export class ConfigurationService {
  private readonly http = inject(HttpClient, { optional: true });
  private readonly platformId = inject(PLATFORM_ID);

  // Estados Reactivos Principales
  readonly parameters = signal<SystemParameterDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly selectedScope = signal<ParameterScope>('BRANCH');
  readonly selectedCategory = signal<ParameterCategory | 'ALL'>('ALL');
  readonly searchQuery = signal<string>('');

  private readonly sessionInactivityTimeoutSubject = new BehaviorSubject<number | null>(null);
  readonly sessionInactivityTimeout$ = this.sessionInactivityTimeoutSubject.asObservable();
  readonly sessionInactivityTimeoutMinutes = signal<number | null>(null);

  // Caché de ETags para HTTP 304 Not Modified
  private readonly etagCache = new Map<string, { etag: string; data: SystemParameterDto[] }>();

  // Parámetros filtrados reactivamente por categoría y búsqueda
  readonly filteredParameters = computed(() => {
    const list = this.parameters();
    const cat = this.selectedCategory();
    const query = this.searchQuery().trim().toLowerCase();

    return list.filter((param) => {
      // Filtro por categoría
      if (cat !== 'ALL' && param.category !== cat) {
        return false;
      }

      // Filtro por texto de búsqueda predictiva multicriterio
      if (query.length > 0) {
        const matchKey = param.key.toLowerCase().includes(query);
        const matchName = param.name.toLowerCase().includes(query);
        const matchDesc = param.description.toLowerCase().includes(query);
        const matchOptions = param.options?.some(
          (opt) =>
            opt.label.toLowerCase().includes(query) ||
            (opt.description && opt.description.toLowerCase().includes(query)) ||
            opt.value.toLowerCase().includes(query)
        ) ?? false;
        const matchHelp =
          (param.help?.impact && param.help.impact.toLowerCase().includes(query)) ||
          (param.help?.example && param.help.example.toLowerCase().includes(query)) ||
          false;

        if (!matchKey && !matchName && !matchDesc && !matchOptions && !matchHelp) {
          return false;
        }
      }

      return true;
    });
  });

  /**
   * Carga los parámetros del backend con soporte de cabeceras ETag y carga diferida por categoría.
   */
  loadParameters(
    scope?: ParameterScope,
    category?: ParameterCategory | null,
    branchId?: string | null
  ): Observable<SystemParameterDto[]> {
    if (!this.http) {
      return of([]);
    }
    const effectiveScope = scope || this.selectedScope();
    let params = new HttpParams().set('scope', effectiveScope);

    if (category) {
      params = params.set('category', category);
    }
    if (branchId) {
      params = params.set('branchId', branchId);
    }

    const cacheKey = `${effectiveScope}:${category || 'ALL'}:${branchId || 'NONE'}`;
    const cachedEntry = this.etagCache.get(cacheKey);

    let headers = new HttpHeaders();
    if (cachedEntry?.etag) {
      headers = headers.set('If-None-Match', cachedEntry.etag);
    }

    this.isLoading.set(true);

    return this.http
      .get<SystemParameterDto[]>('/api/v1/parameters', {
        params,
        headers,
        observe: 'response',
      })
      .pipe(
        map((response: HttpResponse<SystemParameterDto[]>) => {
          this.isLoading.set(false);
          if (response.status === 200 && response.body) {
            const etag = response.headers.get('ETag');
            if (etag) {
              this.etagCache.set(cacheKey, { etag, data: response.body });
            }
            this.parameters.set(response.body);
            this.syncTimeoutFromParameterList(response.body);
            return response.body;
          }
          return this.parameters();
        }),
        catchError((err) => {
          this.isLoading.set(false);
          // Si el servidor retorna 304 Not Modified, reutilizar datos en caché
          if (err.status === 304 && cachedEntry) {
            this.parameters.set(cachedEntry.data);
            this.syncTimeoutFromParameterList(cachedEntry.data);
            return of(cachedEntry.data);
          }
          throw err;
        })
      );
  }

  /**
   * Mutación atómica PATCH sobre un parámetro individual con actualización optimista.
   */
  updateParameter(
    key: string,
    request: UpdateParameterRequest
  ): Observable<SystemParameterDto> {
    if (!this.http) {
      return of();
    }
    return this.http
      .patch<SystemParameterDto>(`/api/v1/parameters/${encodeURIComponent(key)}`, request)
      .pipe(
        tap((updated) => {
          // Actualización reactiva instantánea en la lista en memoria (0 ms)
          this.parameters.update((list) =>
            list.map((item) => (item.key === updated.key ? updated : item))
          );
          this.etagCache.clear();
          if (updated.key === SESSION_INACTIVITY_TIMEOUT_PARAM_KEY) {
            this.syncTimeoutFromParameterList([updated]);
          }
        })
      );
  }

  /**
   * Restablece el parámetro al valor corporativo heredado (DELETE /api/v1/parameters/{key}).
   */
  resetParameter(
    key: string,
    scope?: ParameterScope,
    branchId?: string | null
  ): Observable<void> {
    if (!this.http) {
      return of(undefined);
    }
    let params = new HttpParams();
    if (scope) {
      params = params.set('scope', scope);
    }
    if (branchId) {
      params = params.set('branchId', branchId);
    }

    return this.http
      .delete<void>(`/api/v1/parameters/${encodeURIComponent(key)}`, { params })
      .pipe(
        tap(() => {
          this.etagCache.clear();
          // Cargar nuevamente para reflejar el valor heredado
          this.loadParameters(scope, null, branchId).subscribe();
        })
      );
  }

  /**
   * Consulta el subconjunto público operativo/UI del tenant sin exigir settings:read.
   */
  loadRuntimeParameters(
    scope: ParameterScope = 'BRANCH',
    category?: ParameterCategory | null,
    branchId?: string | null
  ): Observable<SystemParameterDto[]> {
    if (!this.http) {
      return of([]);
    }
    let params = new HttpParams().set('scope', scope);
    if (category) {
      params = params.set('category', category);
    }
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    const headers = new HttpHeaders().set('X-Skip-Error-Toast', 'true');
    return this.http
      .get<SystemParameterDto[]>('/api/v1/parameters/runtime', { params, headers })
      .pipe(catchError(() => of([])));
  }

  /**
   * Consulta silenciosamente el parámetro security.session_inactivity_timeout_minutes
   * a nivel TENANT para sincronizar el temporizador de inactividad sin mostrar toasts ante 403/offline.
   */
  loadSessionInactivityTimeout(tenantId?: string | null): Observable<number | null> {
    if (!this.http) {
      return of(null);
    }
    const params = new HttpParams().set('scope', 'TENANT').set('category', 'SECURITY');
    const headers = new HttpHeaders().set('X-Skip-Error-Toast', 'true');

    return this.http
      .get<SystemParameterDto[]>('/api/v1/parameters/runtime', { params, headers })
      .pipe(
        map((list) => {
          const param = (list || []).find((p) => p.key === SESSION_INACTIVITY_TIMEOUT_PARAM_KEY);
          if (!param) {
            return null;
          }
          const parsed = Number(param.effectiveValue || param.defaultValue);
          if (Number.isFinite(parsed) && parsed > 0) {
            this.applySessionInactivityTimeout(parsed, tenantId);
            return parsed;
          }
          return null;
        }),
        catchError(() => {
          const cached = this.getCachedSessionInactivityTimeout(tenantId);
          if (cached !== null) {
            this.applySessionInactivityTimeout(cached, tenantId);
            return of(cached);
          }
          return of(null);
        })
      );
  }

  /**
   * Consulta silenciosamente el parámetro company.default_theme a nivel TENANT
   * para aplicar el tema corporativo por defecto cuando el usuario aún no personalizó su preferencia.
   */
  loadTenantDefaultTheme(): Observable<string | null> {
    if (!this.http) {
      return of(null);
    }
    const params = new HttpParams().set('scope', 'TENANT').set('category', 'GENERAL');
    const headers = new HttpHeaders().set('X-Skip-Error-Toast', 'true');

    return this.http
      .get<SystemParameterDto[]>('/api/v1/parameters/runtime', { params, headers })
      .pipe(
        map((list) => {
          const param = (list || []).find((p) => p.key === COMPANY_DEFAULT_THEME_PARAM_KEY);
          const val = (param?.effectiveValue || param?.defaultValue || '').trim();
          return val.length > 0 ? val : null;
        }),
        catchError(() => of(null))
      );
  }

  getCachedSessionInactivityTimeout(tenantId?: string | null): number | null {
    if (!tenantId || !this.isBrowser()) {
      return null;
    }
    try {
      const raw = localStorage.getItem(`${SESSION_TIMEOUT_CACHE_PREFIX}${tenantId}`);
      if (!raw) {
        return null;
      }
      const parsed = Number(raw);
      return Number.isFinite(parsed) && parsed > 0 ? parsed : null;
    } catch {
      return null;
    }
  }

  restoreCachedSessionInactivityTimeout(tenantId?: string | null): number | null {
    const cached = this.getCachedSessionInactivityTimeout(tenantId);
    if (cached !== null) {
      const normalized = Math.floor(cached);
      this.sessionInactivityTimeoutMinutes.set(normalized);
      this.sessionInactivityTimeoutSubject.next(normalized);
      return normalized;
    }
    return null;
  }

  clearSessionCache(): void {
    this.etagCache.clear();
    this.parameters.set([]);
    this.sessionInactivityTimeoutMinutes.set(null);
    this.sessionInactivityTimeoutSubject.next(null);
  }

  private syncTimeoutFromParameterList(params: SystemParameterDto[], tenantId?: string | null): void {
    const param = params.find((p) => p.key === SESSION_INACTIVITY_TIMEOUT_PARAM_KEY);
    if (!param) {
      return;
    }
    const parsed = Number(param.effectiveValue || param.defaultValue);
    if (Number.isFinite(parsed) && parsed > 0) {
      this.applySessionInactivityTimeout(parsed, tenantId);
    }
  }

  private applySessionInactivityTimeout(minutes: number, tenantId?: string | null): void {
    const normalized = Math.floor(minutes);
    if (normalized <= 0) {
      return;
    }
    this.sessionInactivityTimeoutMinutes.set(normalized);
    this.sessionInactivityTimeoutSubject.next(normalized);
    if (tenantId && this.isBrowser()) {
      try {
        localStorage.setItem(`${SESSION_TIMEOUT_CACHE_PREFIX}${tenantId}`, String(normalized));
      } catch {
        // Ignorar errores de almacenamiento
      }
    }
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId) && typeof window !== 'undefined';
  }

  setSearchQuery(query: string): void {
    this.searchQuery.set(query);
  }

  setSelectedCategory(category: ParameterCategory | 'ALL'): void {
    this.selectedCategory.set(category);
  }

  setSelectedScope(scope: ParameterScope): void {
    this.selectedScope.set(scope);
  }
}
