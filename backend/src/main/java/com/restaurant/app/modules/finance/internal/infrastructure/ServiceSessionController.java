package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.finance.api.ServiceSessionOverviewDto;
import com.restaurant.app.modules.finance.internal.application.ServiceSessionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/finance")
class ServiceSessionController {

    private final ServiceSessionService serviceSessionService;

    ServiceSessionController(ServiceSessionService serviceSessionService) {
        this.serviceSessionService = serviceSessionService;
    }

    @GetMapping("/service-sessions")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'finance:reports', 'catalog:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<ServiceSessionOverviewDto>> listServiceSessions(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(serviceSessionService.listServiceSessions(branchId, limit));
    }

    @PostMapping("/service-sessions/open")
    @PreAuthorize("hasAnyAuthority('finance:shifts_supervisor', 'finance:shifts', 'catalog:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ServiceSessionOverviewDto> openServiceSession(
        @Valid @RequestBody ConfigureServiceSessionRequest request
    ) {
        return ResponseEntity.ok(serviceSessionService.openServiceSession(request));
    }

    @PostMapping("/service-sessions/{sessionId}/close")
    @PreAuthorize("hasAnyAuthority('finance:shifts_supervisor', 'finance:shifts') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ServiceSessionOverviewDto> closeServiceSession(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(serviceSessionService.closeServiceSession(sessionId));
    }
}
