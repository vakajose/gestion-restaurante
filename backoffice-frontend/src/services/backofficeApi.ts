import { apiRequest } from './httpClient';
import type {
  AssignPlanRequest,
  AuditLogDto,
  BackofficeTenantDetailDto,
  BackofficeTenantListItemDto,
  CreatePlanRequest,
  CreatePlatformAdminRequest,
  DashboardOverviewDto,
  EnvironmentOverviewDto,
  FailedProcessDto,
  FailedProcessStatus,
  GrantGraceRequest,
  HealthOverviewDto,
  LoggerEntryDto,
  LoggersOverviewDto,
  MailConfigDto,
  MailMessageDetailDto,
  MailMessageStatus,
  MailMessageSummaryDto,
  MailQueueStatsDto,
  MailTemplateDto,
  MailTemplatePreviewResponse,
  MailTestResultDto,
  MetricsOverviewDto,
  OnboardingRequest,
  OnboardingResultDto,
  PageResponse,
  PaymentRecordResultDto,
  PlanCategory,
  PlatformAdminDto,
  PlatformAuthResponse,
  PlatformBrandingDto,
  PlatformPasswordPolicyDto,
  PlatformPrincipal,
  PlatformSettingDto,
  PreviewMailTemplateRequest,
  ReactivateRequest,
  RecordPaymentRequest,
  StorageConnectionTestResult,
  SubscriptionChargeDto,
  SubscriptionPaymentDto,
  SubscriptionPlanDto,
  SubscriptionStatus,
  SuspendTenantRequest,
  SuspensionMode,
  SystemProgramDto,
  TenantChargesSummaryDto,
  TenantEntitlementView,
  TenantProgramsAndMenuDto,
  TenantTelemetryReportDto,
  TenantUserDto,
  UpdateMailConfigRequest,
  UpdateMailTemplateRequest,
  UpdatePlanRequest,
  UpdateQuotasRequest,
  UpdateTenantMenuRequest,
  UpdateTenantProgramsRequest,
  UpdateVerticalProfileRequest,
  VerticalProfileDto,
} from '../types/api';

export const brandingApi = {
  getBranding(): Promise<PlatformBrandingDto> {
    return apiRequest<PlatformBrandingDto>('/api/v1/public/platform/branding', {
      skipAuth: true,
    });
  },
};

export const authApi = {
  login(login: string, password: string): Promise<PlatformAuthResponse> {
    return apiRequest<PlatformAuthResponse>('/api/v1/backoffice/auth/login', {
      method: 'POST',
      body: { login, password },
      skipAuth: true,
    });
  },

  logout(): Promise<{ message: string }> {
    return apiRequest<{ message: string }>('/api/v1/backoffice/auth/logout', {
      method: 'POST',
      body: {},
      skipRefreshRetry: true,
    });
  },

  me(): Promise<PlatformPrincipal> {
    return apiRequest<PlatformPrincipal>('/api/v1/backoffice/auth/me');
  },

  changePassword(currentPassword: string, newPassword: string): Promise<PlatformPrincipal> {
    return apiRequest<PlatformPrincipal>('/api/v1/backoffice/auth/change-password', {
      method: 'POST',
      body: { currentPassword, newPassword },
    });
  },

  getPasswordPolicy(): Promise<PlatformPasswordPolicyDto> {
    return apiRequest<PlatformPasswordPolicyDto>('/api/v1/backoffice/auth/password-policy');
  },
};

export interface TenantListFilters {
  search?: string;
  status?: SubscriptionStatus | '';
  hasDebt?: boolean | null;
  overQuota?: boolean | null;
}

export const tenantsApi = {
  getDashboardOverview(): Promise<DashboardOverviewDto> {
    return apiRequest<DashboardOverviewDto>('/api/v1/backoffice/dashboard/overview');
  },

  listTenants(filters: TenantListFilters = {}): Promise<BackofficeTenantListItemDto[]> {
    return apiRequest<BackofficeTenantListItemDto[]>('/api/v1/backoffice/tenants', {
      query: {
        search: filters.search,
        status: filters.status || undefined,
        hasDebt: filters.hasDebt === null ? undefined : filters.hasDebt,
        overQuota: filters.overQuota === null ? undefined : filters.overQuota,
      },
    });
  },

  provisionTenant(payload: OnboardingRequest): Promise<OnboardingResultDto> {
    return apiRequest<OnboardingResultDto>('/api/v1/backoffice/tenants', {
      method: 'POST',
      body: payload,
    });
  },

  getTenantDetail(tenantId: string): Promise<BackofficeTenantDetailDto> {
    return apiRequest<BackofficeTenantDetailDto>(`/api/v1/backoffice/tenants/${tenantId}`);
  },

  getTenantTelemetry(tenantId: string, from?: string, to?: string): Promise<TenantTelemetryReportDto> {
    return apiRequest<TenantTelemetryReportDto>(`/api/v1/backoffice/tenants/${tenantId}/telemetry`, {
      query: { from, to },
    });
  },

  listUsers(tenantId: string): Promise<TenantUserDto[]> {
    return apiRequest<TenantUserDto[]>(`/api/v1/backoffice/tenants/${tenantId}/users`);
  },

  resetUserPassword(tenantId: string, userId: string, newPassword: string): Promise<TenantUserDto> {
    return apiRequest<TenantUserDto>(
      `/api/v1/backoffice/tenants/${tenantId}/users/${userId}/reset-password`,
      {
        method: 'POST',
        body: { newPassword },
      },
    );
  },

  toggleUserStatus(tenantId: string, userId: string, isActive: boolean): Promise<TenantUserDto> {
    return apiRequest<TenantUserDto>(
      `/api/v1/backoffice/tenants/${tenantId}/users/${userId}/status`,
      {
        method: 'PATCH',
        body: { isActive },
      },
    );
  },

  getProgramsAndMenu(tenantId: string): Promise<TenantProgramsAndMenuDto> {
    return apiRequest<TenantProgramsAndMenuDto>(
      `/api/v1/backoffice/tenants/${tenantId}/programs-and-menu`,
    );
  },

  updatePrograms(
    tenantId: string,
    payload: UpdateTenantProgramsRequest,
  ): Promise<TenantProgramsAndMenuDto> {
    return apiRequest<TenantProgramsAndMenuDto>(
      `/api/v1/backoffice/tenants/${tenantId}/programs`,
      {
        method: 'PUT',
        body: payload,
      },
    );
  },

  updateMenu(tenantId: string, payload: UpdateTenantMenuRequest): Promise<TenantProgramsAndMenuDto> {
    return apiRequest<TenantProgramsAndMenuDto>(
      `/api/v1/backoffice/tenants/${tenantId}/menu`,
      {
        method: 'PUT',
        body: payload,
      },
    );
  },

  resetMenu(tenantId: string): Promise<TenantProgramsAndMenuDto> {
    return apiRequest<TenantProgramsAndMenuDto>(
      `/api/v1/backoffice/tenants/${tenantId}/menu`,
      {
        method: 'DELETE',
      },
    );
  },
};

export const subscriptionsApi = {
  assignPlan(tenantId: string, payload: AssignPlanRequest): Promise<TenantEntitlementView> {
    return apiRequest<TenantEntitlementView>(`/api/v1/backoffice/tenants/${tenantId}/subscription/assign-plan`, {
      method: 'POST',
      body: payload,
    });
  },

  updateQuotas(tenantId: string, payload: UpdateQuotasRequest): Promise<TenantEntitlementView> {
    return apiRequest<TenantEntitlementView>(`/api/v1/backoffice/tenants/${tenantId}/subscription/quotas`, {
      method: 'PUT',
      body: payload,
    });
  },

  grantGrace(tenantId: string, payload: GrantGraceRequest): Promise<TenantEntitlementView> {
    return apiRequest<TenantEntitlementView>(`/api/v1/backoffice/tenants/${tenantId}/subscription/grace`, {
      method: 'POST',
      body: payload,
    });
  },

  suspend(tenantId: string, payload: SuspendTenantRequest): Promise<TenantEntitlementView> {
    return apiRequest<TenantEntitlementView>(`/api/v1/backoffice/tenants/${tenantId}/subscription/suspend`, {
      method: 'POST',
      body: payload,
    });
  },

  reactivate(tenantId: string, payload: ReactivateRequest): Promise<TenantEntitlementView> {
    return apiRequest<TenantEntitlementView>(`/api/v1/backoffice/tenants/${tenantId}/subscription/reactivate`, {
      method: 'POST',
      body: payload,
    });
  },

  updateExpirePolicy(tenantId: string, mode: Exclude<SuspensionMode, 'NONE'>): Promise<TenantEntitlementView> {
    return apiRequest<TenantEntitlementView>(`/api/v1/backoffice/tenants/${tenantId}/subscription/expire-policy`, {
      method: 'PATCH',
      body: { mode },
    });
  },

  listCharges(tenantId: string): Promise<TenantChargesSummaryDto> {
    return apiRequest<TenantChargesSummaryDto>(`/api/v1/backoffice/tenants/${tenantId}/charges`);
  },

  listPayments(tenantId: string): Promise<SubscriptionPaymentDto[]> {
    return apiRequest<SubscriptionPaymentDto[]>(`/api/v1/backoffice/tenants/${tenantId}/payments`);
  },

  recordPayment(tenantId: string, payload: RecordPaymentRequest): Promise<PaymentRecordResultDto> {
    return apiRequest<PaymentRecordResultDto>(`/api/v1/backoffice/tenants/${tenantId}/payments`, {
      method: 'POST',
      body: payload,
    });
  },

  waiveCharge(chargeId: string, reason: string): Promise<SubscriptionChargeDto> {
    return apiRequest<SubscriptionChargeDto>(`/api/v1/backoffice/charges/${chargeId}/waive`, {
      method: 'PATCH',
      body: { reason },
    });
  },
};

export const plansApi = {
  listAll(category?: PlanCategory): Promise<SubscriptionPlanDto[]> {
    return apiRequest<SubscriptionPlanDto[]>('/api/v1/backoffice/plans', {
      query: category ? { category } : undefined,
    });
  },

  create(payload: CreatePlanRequest): Promise<SubscriptionPlanDto> {
    return apiRequest<SubscriptionPlanDto>('/api/v1/backoffice/plans', {
      method: 'POST',
      body: payload,
    });
  },

  update(planId: string, payload: UpdatePlanRequest): Promise<SubscriptionPlanDto> {
    return apiRequest<SubscriptionPlanDto>(`/api/v1/backoffice/plans/${planId}`, {
      method: 'PUT',
      body: payload,
    });
  },

  updateStatus(planId: string, isActive: boolean): Promise<SubscriptionPlanDto> {
    return apiRequest<SubscriptionPlanDto>(`/api/v1/backoffice/plans/${planId}/status`, {
      method: 'PATCH',
      body: { isActive },
    });
  },
};

export const adminsApi = {
  listAll(): Promise<PlatformAdminDto[]> {
    return apiRequest<PlatformAdminDto[]>('/api/v1/backoffice/admins');
  },

  create(payload: CreatePlatformAdminRequest): Promise<PlatformAdminDto> {
    return apiRequest<PlatformAdminDto>('/api/v1/backoffice/admins', {
      method: 'POST',
      body: payload,
    });
  },

  updateStatus(adminId: string, isActive: boolean): Promise<PlatformAdminDto> {
    return apiRequest<PlatformAdminDto>(`/api/v1/backoffice/admins/${adminId}/status`, {
      method: 'PATCH',
      body: { isActive },
    });
  },
};

export interface AuditLogQuery {
  actor?: string;
  action?: string;
  search?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}

export const operationsApi = {
  listSettings(): Promise<PlatformSettingDto[]> {
    return apiRequest<PlatformSettingDto[]>('/api/v1/backoffice/settings');
  },

  updateSetting(settingKey: string, value: string): Promise<PlatformSettingDto> {
    return apiRequest<PlatformSettingDto>(`/api/v1/backoffice/settings/${encodeURIComponent(settingKey)}`, {
      method: 'PUT',
      body: { value },
    });
  },

  testActiveStorageConnection(): Promise<StorageConnectionTestResult> {
    return apiRequest<StorageConnectionTestResult>('/api/v1/backoffice/storage/test-connection', {
      method: 'POST',
    });
  },

  getHealth(): Promise<HealthOverviewDto> {
    return apiRequest<HealthOverviewDto>('/api/v1/backoffice/observability/health');
  },

  getMetrics(): Promise<MetricsOverviewDto> {
    return apiRequest<MetricsOverviewDto>('/api/v1/backoffice/observability/metrics');
  },

  getLoggers(prefix = 'com.restaurant.app'): Promise<LoggersOverviewDto> {
    return apiRequest<LoggersOverviewDto>('/api/v1/backoffice/observability/loggers', {
      query: { prefix },
    });
  },

  configureLogger(loggerName: string, configuredLevel: string): Promise<LoggerEntryDto> {
    return apiRequest<LoggerEntryDto>(
      `/api/v1/backoffice/observability/loggers/${encodeURIComponent(loggerName)}`,
      {
        method: 'PUT',
        body: { configuredLevel },
      },
    );
  },

  getEnvironment(): Promise<EnvironmentOverviewDto> {
    return apiRequest<EnvironmentOverviewDto>('/api/v1/backoffice/observability/environment');
  },

  listFailedProcesses(
    query: { tenantId?: string; status?: FailedProcessStatus; page: number; size: number },
  ): Promise<PageResponse<FailedProcessDto>> {
    return apiRequest<PageResponse<FailedProcessDto>>('/api/v1/backoffice/observability/failed-processes', { query });
  },

  retryFailedProcess(id: string): Promise<void> {
    return apiRequest<void>(`/api/v1/backoffice/observability/failed-processes/${id}/retry`, { method: 'POST' });
  },

  searchAuditLogs(query: AuditLogQuery = {}): Promise<PageResponse<AuditLogDto>> {
    return apiRequest<PageResponse<AuditLogDto>>('/api/v1/backoffice/audit-logs', {
      query: {
        actor: query.actor,
        action: query.action,
        search: query.search,
        from: query.from,
        to: query.to,
        page: query.page ?? 0,
        size: query.size ?? 25,
      },
    });
  },
};

export const programsApi = {
  listAll(): Promise<SystemProgramDto[]> {
    return apiRequest<SystemProgramDto[]>('/api/v1/backoffice/programs');
  },
};

export const verticalsApi = {
  listAll(): Promise<VerticalProfileDto[]> {
    return apiRequest<VerticalProfileDto[]>('/api/v1/backoffice/verticals');
  },

  getOne(code: string): Promise<VerticalProfileDto> {
    return apiRequest<VerticalProfileDto>(`/api/v1/backoffice/verticals/${encodeURIComponent(code)}`);
  },

  update(code: string, payload: UpdateVerticalProfileRequest): Promise<VerticalProfileDto> {
    return apiRequest<VerticalProfileDto>(`/api/v1/backoffice/verticals/${encodeURIComponent(code)}`, {
      method: 'PUT',
      body: payload,
    });
  },

  getPrograms(code: string): Promise<string[]> {
    return apiRequest<string[]>(`/api/v1/backoffice/verticals/${encodeURIComponent(code)}/programs`);
  },

  updatePrograms(code: string, programCodes: string[]): Promise<string[]> {
    return apiRequest<string[]>(`/api/v1/backoffice/verticals/${encodeURIComponent(code)}/programs`, {
      method: 'PUT',
      body: { programCodes },
    });
  },

  resetMenu(code: string): Promise<VerticalProfileDto> {
    return apiRequest<VerticalProfileDto>(`/api/v1/backoffice/verticals/${encodeURIComponent(code)}/menu/reset`, {
      method: 'POST',
    });
  },
};

export interface MailMessageQuery {
  status?: MailMessageStatus | '';
  templateCode?: string;
  recipient?: string;
  page?: number;
  size?: number;
}

export const mailApi = {
  getConfig(): Promise<MailConfigDto> {
    return apiRequest<MailConfigDto>('/api/v1/backoffice/mail/config');
  },

  updateConfig(payload: UpdateMailConfigRequest): Promise<MailConfigDto> {
    return apiRequest<MailConfigDto>('/api/v1/backoffice/mail/config', {
      method: 'PUT',
      body: payload,
    });
  },

  sendTestEmail(recipientEmail: string): Promise<MailTestResultDto> {
    return apiRequest<MailTestResultDto>('/api/v1/backoffice/mail/test', {
      method: 'POST',
      body: { recipientEmail },
    });
  },

  listTemplates(): Promise<MailTemplateDto[]> {
    return apiRequest<MailTemplateDto[]>('/api/v1/backoffice/mail/templates');
  },

  updateTemplate(code: string, payload: UpdateMailTemplateRequest): Promise<MailTemplateDto> {
    return apiRequest<MailTemplateDto>(`/api/v1/backoffice/mail/templates/${encodeURIComponent(code)}`, {
      method: 'PUT',
      body: payload,
    });
  },

  resetTemplate(code: string): Promise<MailTemplateDto> {
    return apiRequest<MailTemplateDto>(`/api/v1/backoffice/mail/templates/${encodeURIComponent(code)}/reset`, {
      method: 'POST',
    });
  },

  previewTemplate(code: string, payload: PreviewMailTemplateRequest): Promise<MailTemplatePreviewResponse> {
    return apiRequest<MailTemplatePreviewResponse>(`/api/v1/backoffice/mail/templates/${encodeURIComponent(code)}/preview`, {
      method: 'POST',
      body: payload,
    });
  },

  sendTemplateTestEmail(code: string, recipientEmail: string): Promise<MailTestResultDto> {
    return apiRequest<MailTestResultDto>(`/api/v1/backoffice/mail/templates/${encodeURIComponent(code)}/test`, {
      method: 'POST',
      body: { recipientEmail },
    });
  },

  getQueueStats(): Promise<MailQueueStatsDto> {
    return apiRequest<MailQueueStatsDto>('/api/v1/backoffice/mail/messages/stats');
  },

  searchMessages(query: MailMessageQuery = {}): Promise<PageResponse<MailMessageSummaryDto>> {
    return apiRequest<PageResponse<MailMessageSummaryDto>>('/api/v1/backoffice/mail/messages', {
      query: {
        status: query.status || undefined,
        templateCode: query.templateCode || undefined,
        recipient: query.recipient || undefined,
        page: query.page ?? 0,
        size: query.size ?? 15,
      },
    });
  },

  getMessageDetail(id: string): Promise<MailMessageDetailDto> {
    return apiRequest<MailMessageDetailDto>(`/api/v1/backoffice/mail/messages/${encodeURIComponent(id)}`);
  },

  retryMessage(id: string): Promise<MailMessageDetailDto> {
    return apiRequest<MailMessageDetailDto>(`/api/v1/backoffice/mail/messages/${encodeURIComponent(id)}/retry`, {
      method: 'POST',
    });
  },

  cancelMessage(id: string): Promise<MailMessageDetailDto> {
    return apiRequest<MailMessageDetailDto>(`/api/v1/backoffice/mail/messages/${encodeURIComponent(id)}/cancel`, {
      method: 'POST',
    });
  },
};
