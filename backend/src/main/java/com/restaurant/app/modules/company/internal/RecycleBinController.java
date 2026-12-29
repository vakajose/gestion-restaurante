package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import com.restaurant.app.core.lifecycle.api.RecycleBinRestoreResponse;
import com.restaurant.app.core.security.TenantContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/company/recycle-bin")
class RecycleBinController {

    private final RecycleBinService recycleBinService;

    RecycleBinController(RecycleBinService recycleBinService) {
        this.recycleBinService = recycleBinService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<List<RecycleBinItemDto>> listItems(
        @RequestParam(required = false) RecycleBinModule module,
        @RequestParam(required = false) LifecycleEntityType entityType,
        @RequestParam(value = "q", required = false) String q
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(recycleBinService.listItems(tenantId, module, entityType, q));
    }

    @PostMapping("/{entityType}/{id}/restore")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<RecycleBinRestoreResponse> restoreItem(
        @PathVariable LifecycleEntityType entityType,
        @PathVariable UUID id
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID actorId = TenantContextHolder.getUserId();
        String actorUsername = TenantContextHolder.getUsername();
        return ResponseEntity.ok(recycleBinService.restoreItem(tenantId, actorId, actorUsername, entityType, id));
    }
}
