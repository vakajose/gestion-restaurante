import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../models/lifecycle.models';
import {
  CreateManualSubscriptionRequest,
  CreateSubscriptionPlanRequest,
  CustomerSubscriptionDto,
  FreezeSubscriptionRequest,
  ReplacePlanTriggersRequest,
  SubscriptionPlanDto,
  SubscriptionStatus,
  SubscriptionSummaryKpisDto,
  UpdateSubscriptionPlanRequest,
} from '../models/gym.models';

@Injectable({
  providedIn: 'root',
})
export class SubscriptionService {
  private readonly http = inject(HttpClient);

  listPlans(activeOnly = false): Observable<SubscriptionPlanDto[]> {
    const params = activeOnly ? new HttpParams().set('activeOnly', 'true') : undefined;
    return this.http.get<SubscriptionPlanDto[]>('/api/v1/subscription-plans', { params });
  }

  createPlan(request: CreateSubscriptionPlanRequest): Observable<SubscriptionPlanDto> {
    return this.http.post<SubscriptionPlanDto>('/api/v1/subscription-plans', request);
  }

  updatePlan(planId: string, request: UpdateSubscriptionPlanRequest): Observable<SubscriptionPlanDto> {
    return this.http.put<SubscriptionPlanDto>(`/api/v1/subscription-plans/${planId}`, request);
  }

  getPlanLifecycleImpact(planId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(
      `/api/v1/subscription-plans/${planId}/lifecycle-impact`,
      { params }
    );
  }

  togglePlanStatus(
    planId: string,
    isActive: boolean,
    execution?: LifecycleExecutionRequest | null
  ): Observable<SubscriptionPlanDto> {
    return this.http.patch<SubscriptionPlanDto>(`/api/v1/subscription-plans/${planId}/status`, {
      isActive,
      ...(execution ? { execution } : {}),
    });
  }

  deletePlan(planId: string, execution?: LifecycleExecutionRequest | null): Observable<void> {
    return this.http.delete<void>(
      `/api/v1/subscription-plans/${planId}`,
      execution ? { body: execution } : undefined
    );
  }

  replaceTriggers(
    planId: string,
    request: ReplacePlanTriggersRequest
  ): Observable<SubscriptionPlanDto> {
    return this.http.put<SubscriptionPlanDto>(
      `/api/v1/subscription-plans/${planId}/triggers`,
      request
    );
  }

  listSubscriptions(filters?: {
    customerId?: string;
    status?: SubscriptionStatus | '';
    expiringSoon?: boolean;
  }): Observable<CustomerSubscriptionDto[]> {
    let params = new HttpParams();
    if (filters?.customerId) {
      params = params.set('customerId', filters.customerId);
    }
    if (filters?.status) {
      params = params.set('status', filters.status);
    }
    if (filters?.expiringSoon) {
      params = params.set('expiringSoon', 'true');
    }
    return this.http.get<CustomerSubscriptionDto[]>('/api/v1/subscriptions', { params });
  }

  getKpis(): Observable<SubscriptionSummaryKpisDto> {
    return this.http.get<SubscriptionSummaryKpisDto>('/api/v1/subscriptions/kpis');
  }

  createManualSubscription(
    request: CreateManualSubscriptionRequest
  ): Observable<CustomerSubscriptionDto> {
    return this.http.post<CustomerSubscriptionDto>('/api/v1/subscriptions/manual', request);
  }

  rescheduleStartDate(
    subscriptionId: string,
    startDate: string
  ): Observable<CustomerSubscriptionDto> {
    return this.http.patch<CustomerSubscriptionDto>(
      `/api/v1/subscriptions/${subscriptionId}/start-date`,
      { startDate }
    );
  }

  freezeSubscription(
    subscriptionId: string,
    request: FreezeSubscriptionRequest
  ): Observable<CustomerSubscriptionDto> {
    return this.http.post<CustomerSubscriptionDto>(
      `/api/v1/subscriptions/${subscriptionId}/freeze`,
      request
    );
  }

  unfreezeSubscription(subscriptionId: string): Observable<CustomerSubscriptionDto> {
    return this.http.post<CustomerSubscriptionDto>(
      `/api/v1/subscriptions/${subscriptionId}/unfreeze`,
      {}
    );
  }

  cancelSubscription(
    subscriptionId: string,
    reason: string
  ): Observable<CustomerSubscriptionDto> {
    return this.http.post<CustomerSubscriptionDto>(
      `/api/v1/subscriptions/${subscriptionId}/cancel`,
      { reason }
    );
  }
}
