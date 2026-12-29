import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, tap, catchError, throwError, of } from 'rxjs';
import {
  DEFAULT_REPORT_DOCUMENT_CATALOG,
  ReportDocumentDefinition,
  ReportTemplate,
  CreateReportTemplateRequest,
  UpdateReportTemplateRequest,
  ReportTemplateAssignment,
  SetTemplateAssignmentRequest,
} from './reporting.models';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../models/lifecycle.models';

@Injectable({
  providedIn: 'root',
})
export class ReportingService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/reporting';

  readonly templates = signal<ReportTemplate[]>([]);
  readonly assignments = signal<ReportTemplateAssignment[]>([]);
  readonly catalog = signal<ReportDocumentDefinition[]>(DEFAULT_REPORT_DOCUMENT_CATALOG);
  readonly isLoading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  getCatalog(): Observable<ReportDocumentDefinition[]> {
    return this.http.get<ReportDocumentDefinition[]>(`${this.baseUrl}/catalog`).pipe(
      tap((items) => {
        if (items && items.length > 0) {
          this.catalog.set(items);
        }
      }),
      catchError(() => of(this.catalog()))
    );
  }

  // Caché reactivo de resolución clave = `${moduleCode}_${reportType}_${branchId || 'TENANT'}`
  private readonly resolvedCache = new Map<string, ReportTemplate>();

  getTemplates(moduleCode?: string, reportType?: string): Observable<ReportTemplate[]> {
    let params = new HttpParams();
    if (moduleCode) params = params.set('moduleCode', moduleCode);
    if (reportType) params = params.set('reportType', reportType);

    this.isLoading.set(true);
    this.errorMessage.set(null);

    return this.http.get<ReportTemplate[]>(`${this.baseUrl}/templates`, { params }).pipe(
      tap((data) => {
        this.templates.set(data || []);
        this.isLoading.set(false);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        this.errorMessage.set('Error al cargar las plantillas de reporte.');
        return throwError(() => err);
      })
    );
  }

  getTemplateById(id: string): Observable<ReportTemplate> {
    return this.http.get<ReportTemplate>(`${this.baseUrl}/templates/${id}`);
  }

  createTemplate(request: CreateReportTemplateRequest): Observable<ReportTemplate> {
    this.isLoading.set(true);
    return this.http.post<ReportTemplate>(`${this.baseUrl}/templates`, request).pipe(
      tap((created) => {
        this.templates.update((prev) => [...prev, created]);
        this.isLoading.set(false);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        return throwError(() => err);
      })
    );
  }

  updateTemplate(id: string, request: UpdateReportTemplateRequest): Observable<ReportTemplate> {
    this.isLoading.set(true);
    return this.http.put<ReportTemplate>(`${this.baseUrl}/templates/${id}`, request).pipe(
      tap((updated) => {
        this.templates.update((prev) => prev.map((t) => (t.id === id ? updated : t)));
        this.invalidateResolvedCache();
        this.isLoading.set(false);
      }),
      catchError((err) => {
        this.isLoading.set(false);
        return throwError(() => err);
      })
    );
  }

  getTemplateLifecycleImpact(id: string, action: LifecycleAction = 'DELETE'): Observable<LifecycleImpactDto> {
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/templates/${id}/lifecycle-impact`, {
      params: { action },
    });
  }

  toggleTemplateStatus(
    id: string,
    isActive: boolean,
    execution?: LifecycleExecutionRequest
  ): Observable<ReportTemplate> {
    return this.http
      .patch<ReportTemplate>(`${this.baseUrl}/templates/${id}/status`, { isActive, execution: execution ?? null })
      .pipe(
        tap((updated) => {
          this.templates.update((prev) => prev.map((t) => (t.id === id ? updated : t)));
          this.invalidateResolvedCache();
        })
      );
  }

  deleteTemplate(id: string, execution?: LifecycleExecutionRequest): Observable<void> {
    this.isLoading.set(true);
    return this.http
      .delete<void>(`${this.baseUrl}/templates/${id}`, execution ? { body: execution } : undefined)
      .pipe(
        tap(() => {
          this.templates.update((prev) => prev.filter((t) => t.id !== id));
          this.invalidateResolvedCache();
          this.isLoading.set(false);
        }),
        catchError((err) => {
          this.isLoading.set(false);
          return throwError(() => err);
        })
      );
  }

  getAssignments(branchId?: string): Observable<ReportTemplateAssignment[]> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);

    return this.http.get<ReportTemplateAssignment[]>(`${this.baseUrl}/assignments`, { params }).pipe(
      tap((data) => this.assignments.set(data || []))
    );
  }

  setAssignment(request: SetTemplateAssignmentRequest): Observable<ReportTemplateAssignment> {
    return this.http.put<ReportTemplateAssignment>(`${this.baseUrl}/assignments`, request).pipe(
      tap((saved) => {
        this.assignments.update((prev) => {
          const index = prev.findIndex(
            (a) =>
              a.moduleCode === saved.moduleCode &&
              a.reportType === saved.reportType &&
              a.branchId === saved.branchId
          );
          if (index >= 0) {
            const next = [...prev];
            next[index] = saved;
            return next;
          }
          return [...prev, saved];
        });
        this.invalidateResolvedCache();
      })
    );
  }

  resolveTemplate(moduleCode: string, reportType: string, branchId?: string): Observable<ReportTemplate> {
    const cacheKey = `${moduleCode}_${reportType}_${branchId || 'TENANT'}`;
    const cached = this.resolvedCache.get(cacheKey);
    if (cached) {
      return of(cached);
    }

    let params = new HttpParams()
      .set('moduleCode', moduleCode)
      .set('reportType', reportType);
    if (branchId) {
      params = params.set('branchId', branchId);
    }

    return this.http.get<ReportTemplate>(`${this.baseUrl}/resolve`, { params }).pipe(
      tap((tpl) => {
        if (tpl) {
          this.resolvedCache.set(cacheKey, tpl);
        }
      })
    );
  }

  private invalidateResolvedCache(): void {
    this.resolvedCache.clear();
  }
}
