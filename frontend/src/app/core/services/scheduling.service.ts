import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { LifecycleAction, LifecycleImpactDto } from '../models/lifecycle.models';
import {
  CalendarShiftDto,
  CreateDisciplineRequest,
  CreateScheduleSpaceRequest,
  CreateShiftTemplateRequest,
  DisciplineDto,
  ScheduleSpaceDto,
  SchedulingStatus,
  ShiftTemplateDto,
  UpdateDisciplineRequest,
  UpdateScheduleSpaceRequest,
  UpdateShiftTemplateRequest,
  UpsertShiftOccurrenceRequest,
} from '../models/scheduling.models';

@Injectable({
  providedIn: 'root',
})
export class SchedulingService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/scheduling';

  // ==================== Disciplinas ====================

  listDisciplines(branchId?: string | null, status?: SchedulingStatus | '' | null): Observable<DisciplineDto[]> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    if (status) params = params.set('status', status);
    return this.http.get<DisciplineDto[]>(`${this.baseUrl}/disciplines`, { params });
  }

  createDiscipline(request: CreateDisciplineRequest): Observable<DisciplineDto> {
    return this.http.post<DisciplineDto>(`${this.baseUrl}/disciplines`, request);
  }

  updateDiscipline(disciplineId: string, request: UpdateDisciplineRequest): Observable<DisciplineDto> {
    return this.http.put<DisciplineDto>(`${this.baseUrl}/${'disciplines'}/${disciplineId}`, request);
  }

  updateDisciplineStatus(disciplineId: string, status: SchedulingStatus): Observable<DisciplineDto> {
    return this.http.patch<DisciplineDto>(`${this.baseUrl}/disciplines/${disciplineId}/status`, { status });
  }

  getDisciplineLifecycleImpact(disciplineId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/disciplines/${disciplineId}/lifecycle-impact`, { params });
  }

  archiveDiscipline(disciplineId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/disciplines/${disciplineId}`);
  }

  // ==================== Salones ====================

  listSpaces(branchId?: string | null, status?: SchedulingStatus | '' | null): Observable<ScheduleSpaceDto[]> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    if (status) params = params.set('status', status);
    return this.http.get<ScheduleSpaceDto[]>(`${this.baseUrl}/spaces`, { params });
  }

  createSpace(request: CreateScheduleSpaceRequest): Observable<ScheduleSpaceDto> {
    return this.http.post<ScheduleSpaceDto>(`${this.baseUrl}/spaces`, request);
  }

  updateSpace(spaceId: string, request: UpdateScheduleSpaceRequest): Observable<ScheduleSpaceDto> {
    return this.http.put<ScheduleSpaceDto>(`${this.baseUrl}/spaces/${spaceId}`, request);
  }

  updateSpaceStatus(spaceId: string, status: SchedulingStatus): Observable<ScheduleSpaceDto> {
    return this.http.patch<ScheduleSpaceDto>(`${this.baseUrl}/spaces/${spaceId}/status`, { status });
  }

  getSpaceLifecycleImpact(spaceId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/spaces/${spaceId}/lifecycle-impact`, { params });
  }

  archiveSpace(spaceId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/spaces/${spaceId}`);
  }

  // ==================== Plantillas ====================

  listTemplates(branchId?: string | null, activeOnly?: boolean | null): Observable<ShiftTemplateDto[]> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    if (activeOnly !== undefined && activeOnly !== null) {
      params = params.set('activeOnly', String(activeOnly));
    }
    return this.http.get<ShiftTemplateDto[]>(`${this.baseUrl}/templates`, { params });
  }

  createTemplate(request: CreateShiftTemplateRequest): Observable<ShiftTemplateDto> {
    return this.http.post<ShiftTemplateDto>(`${this.baseUrl}/templates`, request);
  }

  updateTemplate(templateId: string, request: UpdateShiftTemplateRequest): Observable<ShiftTemplateDto> {
    return this.http.put<ShiftTemplateDto>(`${this.baseUrl}/templates/${templateId}`, request);
  }

  updateTemplateStatus(templateId: string, active: boolean): Observable<ShiftTemplateDto> {
    return this.http.patch<ShiftTemplateDto>(`${this.baseUrl}/templates/${templateId}/status`, { active });
  }

  getTemplateLifecycleImpact(templateId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/templates/${templateId}/lifecycle-impact`, { params });
  }

  archiveTemplate(templateId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/templates/${templateId}`);
  }

  // ==================== Calendario ====================

  getCalendar(filters: {
    branchId?: string | null;
    from: string;
    to: string;
    staffMemberId?: string | null;
    disciplineId?: string | null;
    spaceId?: string | null;
  }): Observable<CalendarShiftDto[]> {
    let params = new HttpParams().set('from', filters.from).set('to', filters.to);
    if (filters.branchId) params = params.set('branchId', filters.branchId);
    if (filters.staffMemberId) params = params.set('staffMemberId', filters.staffMemberId);
    if (filters.disciplineId) params = params.set('disciplineId', filters.disciplineId);
    if (filters.spaceId) params = params.set('spaceId', filters.spaceId);
    return this.http.get<CalendarShiftDto[]>(`${this.baseUrl}/calendar`, { params });
  }

  upsertOccurrence(request: UpsertShiftOccurrenceRequest): Observable<CalendarShiftDto> {
    return this.http.post<CalendarShiftDto>(`${this.baseUrl}/occurrences`, request);
  }

  deleteOccurrence(occurrenceId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/occurrences/${occurrenceId}`);
  }
}
