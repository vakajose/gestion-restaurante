package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.modules.reporting.api.CreateReportTemplateRequest;
import com.restaurant.app.modules.reporting.api.ReportTemplateAssignmentDto;
import com.restaurant.app.modules.reporting.api.ReportTemplateDto;
import com.restaurant.app.modules.reporting.api.ReportingPublicApi;
import com.restaurant.app.modules.reporting.api.SetTemplateAssignmentRequest;
import com.restaurant.app.modules.reporting.api.UpdateReportTemplateRequest;

import java.util.List;
import java.util.UUID;

interface ReportingService extends ReportingPublicApi {

    ReportTemplateDto createTemplate(UUID tenantId, CreateReportTemplateRequest request);

    ReportTemplateDto updateTemplate(UUID tenantId, UUID templateId, UpdateReportTemplateRequest request);

    void deleteTemplate(UUID tenantId, UUID templateId);

    List<ReportTemplateAssignmentDto> getAssignments(UUID tenantId, UUID branchId);

    ReportTemplateAssignmentDto setAssignment(UUID tenantId, SetTemplateAssignmentRequest request);
}
