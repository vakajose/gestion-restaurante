import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AttributionRule, ContractSchedule, PlanDiscipline, VisitReview } from '../models/attribution.models';

/** A qué disciplina cuenta cada ingreso: reparto del plan, horarios del contrato, regla y ajustes. */
@Injectable({ providedIn: 'root' })
export class AttributionService {
  private readonly http = inject(HttpClient);
  private readonly compensationUrl = '/api/v1/compensation';

  getRule(branchId: string): Observable<AttributionRule> {
    return this.http.get<AttributionRule>(`${this.compensationUrl}/attribution-rule`, { params: { branchId } });
  }

  saveRule(branchId: string, rule: AttributionRule): Observable<AttributionRule> {
    return this.http.put<AttributionRule>(`${this.compensationUrl}/attribution-rule`, rule, { params: { branchId } });
  }

  getPlanDisciplines(planId: string): Observable<PlanDiscipline[]> {
    return this.http.get<PlanDiscipline[]>(`/api/v1/subscription-plans/${planId}/disciplines`);
  }

  savePlanDisciplines(planId: string, disciplines: PlanDiscipline[]): Observable<PlanDiscipline[]> {
    return this.http.put<PlanDiscipline[]>(`/api/v1/subscription-plans/${planId}/disciplines`, disciplines);
  }

  getSchedules(subscriptionId: string): Observable<ContractSchedule[]> {
    return this.http.get<ContractSchedule[]>(`/api/v1/subscriptions/${subscriptionId}/schedules`);
  }

  saveSchedules(subscriptionId: string, schedules: ContractSchedule[]): Observable<ContractSchedule[]> {
    return this.http.put<ContractSchedule[]>(`/api/v1/subscriptions/${subscriptionId}/schedules`, schedules);
  }

  listVisits(branchId: string, from: string, to: string): Observable<VisitReview[]> {
    const params = new HttpParams().set('branchId', branchId).set('from', from).set('to', to);
    return this.http.get<VisitReview[]>(`${this.compensationUrl}/attributions`, { params });
  }

  adjustVisit(attendanceId: string, disciplineIds: string[], notes: string | null): Observable<void> {
    return this.http.put<void>(`${this.compensationUrl}/attributions/${attendanceId}`, { disciplineIds, notes });
  }

  disciplineWarnings(
    branchId: string,
    disciplines: { disciplineId: string; revenueWeightPct: number }[]
  ): Observable<string[]> {
    return this.http.post<string[]>(`${this.compensationUrl}/discipline-warnings`, { branchId, disciplines });
  }
}
