package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleStatusUpdateRequest;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.reporting.api.CreateReportTemplateRequest;
import com.restaurant.app.modules.reporting.api.ReportDocumentDefinitionDto;
import com.restaurant.app.modules.reporting.api.ReportTemplateAssignmentDto;
import com.restaurant.app.modules.reporting.api.ReportTemplateDto;
import com.restaurant.app.modules.reporting.api.SetTemplateAssignmentRequest;
import com.restaurant.app.modules.reporting.api.TcpPrintRequest;
import com.restaurant.app.modules.reporting.api.TcpPrintResultDto;
import com.restaurant.app.modules.reporting.api.UpdateReportTemplateRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reporting")
class ReportingController {

    private final ReportingService reportingService;
    private final ObjectProvider<TcpPrinterClientService> tcpPrinterClientServiceProvider;

    ReportingController(ReportingService reportingService) {
        this(reportingService, null);
    }

    @Autowired
    ReportingController(
        ReportingService reportingService,
        ObjectProvider<TcpPrinterClientService> tcpPrinterClientServiceProvider
    ) {
        this.reportingService = reportingService;
        this.tcpPrinterClientServiceProvider = tcpPrinterClientServiceProvider;
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<ReportDocumentDefinitionDto>> getDocumentCatalog() {
        return ResponseEntity.ok(reportingService.getDocumentCatalog());
    }

    @GetMapping("/templates")
    public ResponseEntity<List<ReportTemplateDto>> getTemplates(
        @RequestParam(name = "moduleCode", required = false) String moduleCode,
        @RequestParam(name = "reportType", required = false) String reportType
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(reportingService.getTemplates(tenantId, moduleCode, reportType));
    }

    @GetMapping("/templates/{id}")
    public ResponseEntity<ReportTemplateDto> getTemplateById(@PathVariable("id") UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(reportingService.getTemplateById(tenantId, id));
    }

    @PostMapping("/templates")
    public ResponseEntity<ReportTemplateDto> createTemplate(@Valid @RequestBody CreateReportTemplateRequest request) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ReportTemplateDto created = reportingService.createTemplate(tenantId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/templates/{id}")
    public ResponseEntity<ReportTemplateDto> updateTemplate(
        @PathVariable("id") UUID id,
        @Valid @RequestBody UpdateReportTemplateRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ReportTemplateDto updated = reportingService.updateTemplate(tenantId, id, request);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/templates/{id}/lifecycle-impact")
    @PreAuthorize("hasAnyAuthority('settings:write', 'reporting:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> getTemplateLifecycleImpact(
        @PathVariable("id") UUID id,
        @RequestParam(name = "action", defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(reportingService.evaluateTemplateLifecycleImpact(tenantId, id, action));
    }

    @PatchMapping("/templates/{id}/status")
    @PreAuthorize("hasAnyAuthority('settings:write', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<ReportTemplateDto> toggleTemplateStatus(
        @PathVariable("id") UUID id,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(
            reportingService.toggleTemplateStatus(tenantId, id, Boolean.TRUE.equals(request.isActive()), request.execution())
        );
    }

    @DeleteMapping("/templates/{id}")
    @PreAuthorize("hasAuthority('reporting:delete')")
    public ResponseEntity<Void> deleteTemplate(
        @PathVariable("id") UUID id,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        reportingService.deleteTemplate(tenantId, id, request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/assignments")
    public ResponseEntity<List<ReportTemplateAssignmentDto>> getAssignments(
        @RequestParam(name = "branchId", required = false) UUID branchId
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(reportingService.getAssignments(tenantId, branchId));
    }

    @PutMapping("/assignments")
    public ResponseEntity<ReportTemplateAssignmentDto> setAssignment(
        @Valid @RequestBody SetTemplateAssignmentRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ReportTemplateAssignmentDto saved = reportingService.setAssignment(tenantId, request);
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/resolve")
    public ResponseEntity<ReportTemplateDto> resolveTemplate(
        @RequestParam("moduleCode") String moduleCode,
        @RequestParam("reportType") String reportType,
        @RequestParam(name = "branchId", required = false) UUID branchId
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        ReportTemplateDto resolved = reportingService.resolveTemplate(tenantId, effectiveBranchId, moduleCode, reportType);
        return ResponseEntity.ok(resolved);
    }

    @PostMapping("/print/tcp")
    @PreAuthorize("hasAuthority('pos:access') or hasAuthority('settings:read') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<TcpPrintResultDto> printThermalTcp(@Valid @RequestBody TcpPrintRequest request) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = request.branchId() != null ? request.branchId() : TenantContextHolder.getBranchId();
        TcpPrinterClientService tcpClient = tcpPrinterClientServiceProvider != null
            ? tcpPrinterClientServiceProvider.getIfAvailable()
            : null;
        if (tcpClient == null) {
            throw new IllegalStateException("Servicio TcpPrinterClientService no disponible");
        }
        return ResponseEntity.ok(tcpClient.dispatch(tenantId, effectiveBranchId, request));
    }
}
