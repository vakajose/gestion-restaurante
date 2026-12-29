package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.subscriptions.api.AccessCredentialDto;
import com.restaurant.app.modules.subscriptions.api.AttendanceLogDto;
import com.restaurant.app.modules.subscriptions.api.CheckInRequest;
import com.restaurant.app.modules.subscriptions.api.CheckInResultDto;
import com.restaurant.app.modules.subscriptions.api.OfflineCheckInBatchRequest;
import com.restaurant.app.modules.subscriptions.api.OfflineCheckInSyncResultDto;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/access")
class AccessControlController {

    private final AccessControlServiceImpl accessControlService;
    private final AccessLiveStreamService liveStreamService;

    AccessControlController(
        AccessControlServiceImpl accessControlService,
        AccessLiveStreamService liveStreamService
    ) {
        this.accessControlService = accessControlService;
        this.liveStreamService = liveStreamService;
    }

    @GetMapping("/credentials/customer/{customerId}")
    @PreAuthorize("hasAnyAuthority('customers:read', 'subscriptions:read', 'access:checkin') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<AccessCredentialDto>> getCustomerCredentials(@PathVariable UUID customerId) {
        return ResponseEntity.ok(accessControlService.getOrEnsureCustomerCredentials(customerId));
    }

    @PostMapping("/credentials/customer/{customerId}/qr/regenerate")
    @PreAuthorize("hasAnyAuthority('customers:write', 'subscriptions:manage') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<AccessCredentialDto> regenerateQr(@PathVariable UUID customerId) {
        return ResponseEntity.ok(accessControlService.regenerateQr(customerId));
    }

    @PostMapping("/check-in")
    @PreAuthorize("hasAnyAuthority('access:checkin', 'access:checkin_kiosk') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CheckInResultDto> checkIn(@Valid @RequestBody CheckInRequest req) {
        return ResponseEntity.ok(accessControlService.checkIn(req));
    }

    @PostMapping("/check-in/sync-offline")
    @PreAuthorize("hasAnyAuthority('access:checkin', 'access:checkin_kiosk') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<OfflineCheckInSyncResultDto> syncOffline(
        @Valid @RequestBody OfflineCheckInBatchRequest batch
    ) {
        return ResponseEntity.ok(accessControlService.syncOfflineBatch(batch));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAnyAuthority('access:logs_read', 'access:checkin', 'access:live_feed') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Page<AttendanceLogDto>> listLogs(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID customerId,
        @RequestParam(required = false) Instant from,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        return ResponseEntity.ok(accessControlService.searchLogs(branchId, customerId, from, PageRequest.of(safePage, safeSize)));
    }

    @GetMapping("/logs/today-count")
    @PreAuthorize("hasAnyAuthority('access:logs_read', 'access:checkin', 'access:live_feed') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Map<String, Long>> getTodayGrantedCount(@RequestParam(required = false) UUID branchId) {
        return ResponseEntity.ok(Map.of("count", accessControlService.countTodayGranted(branchId)));
    }

    @GetMapping(value = "/live-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAnyAuthority('access:live_feed', 'access:checkin') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public SseEmitter liveStream(
        @RequestParam(required = false) UUID branchId,
        HttpServletResponse response
    ) {
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache, no-store, max-age=0, must-revalidate");
        UUID tenantId = TenantContextHolder.getTenantId();
        return liveStreamService.subscribe(tenantId, branchId);
    }
}
