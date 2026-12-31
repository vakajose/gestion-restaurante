package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.recovery.api.FailedProcessDto;
import com.restaurant.app.core.recovery.api.FailedProcessFilter;
import com.restaurant.app.core.recovery.api.FailedProcessQueryApi;
import com.restaurant.app.core.recovery.api.FailedProcessStatus;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.TenantDto;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Procesos que fallaron después de una venta en cualquier empresa, con reintento manual. */
@RestController
@RequestMapping("/api/v1/backoffice/observability/failed-processes")
@PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
class FailedProcessController {

    private final FailedProcessQueryApi failedProcesses;
    private final CompanyPublicApi companies;
    private final PlatformAuditService auditService;

    FailedProcessController(
        FailedProcessQueryApi failedProcesses, CompanyPublicApi companies, PlatformAuditService auditService
    ) {
        this.failedProcesses = failedProcesses;
        this.companies = companies;
        this.auditService = auditService;
    }

    record FailedProcessRow(
        UUID id,
        UUID tenantId,
        String tenantName,
        String process,
        String label,
        String detail,
        Instant occurredAt,
        FailedProcessStatus status,
        int retries,
        Instant nextAttemptAt,
        String lastError
    ) {
    }

    @GetMapping
    Page<FailedProcessRow> list(
        @RequestParam(required = false) UUID tenantId,
        @RequestParam(required = false) FailedProcessStatus status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Map<UUID, String> names = companies.listAllCompanies().stream()
            .collect(Collectors.toMap(TenantDto::id, TenantDto::legalName));
        return failedProcesses.list(new FailedProcessFilter(tenantId, null, null, status), page, size)
            .map(process -> toRow(process, names.get(process.tenantId())));
    }

    @PostMapping("/{id}/retry")
    ResponseEntity<Void> retry(
        @PathVariable UUID id,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest request
    ) {
        FailedProcessDto process = failedProcesses.retry(id);
        auditService.record(
            actor, "FAILED_PROCESS_RETRIED", "FAILED_PROCESS", id.toString(),
            Map.of("process", process.process(), "tenantId", process.tenantId().toString()),
            PlatformAuditService.resolveClientIp(request));
        return ResponseEntity.accepted().build();
    }

    private static FailedProcessRow toRow(FailedProcessDto process, String tenantName) {
        return new FailedProcessRow(
            process.id(), process.tenantId(), tenantName, process.process(), process.label(), process.detail(),
            process.occurredAt(), process.status(), process.retries(), process.nextAttemptAt(), process.lastError());
    }
}
