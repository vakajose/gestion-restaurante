package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.subscriptions.api.CancelSubscriptionRequest;
import com.restaurant.app.modules.subscriptions.api.CreateManualSubscriptionRequest;
import com.restaurant.app.modules.subscriptions.api.CustomerSubscriptionDto;
import com.restaurant.app.modules.subscriptions.api.FreezeSubscriptionRequest;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import com.restaurant.app.modules.subscriptions.api.SubscriptionSummaryKpisDto;
import com.restaurant.app.modules.subscriptions.api.UpdateStartDateRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/subscriptions")
class CustomerSubscriptionController {

    private final CustomerSubscriptionServiceImpl subscriptionService;

    CustomerSubscriptionController(CustomerSubscriptionServiceImpl subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('subscriptions:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CustomerSubscriptionDto>> listSubscriptions(
        @RequestParam(required = false) UUID customerId,
        @RequestParam(required = false) SubscriptionStatus status,
        @RequestParam(defaultValue = "false") boolean expiringSoon
    ) {
        return ResponseEntity.ok(subscriptionService.listFiltered(customerId, status, expiringSoon));
    }

    @GetMapping("/kpis")
    @PreAuthorize("hasAuthority('subscriptions:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<SubscriptionSummaryKpisDto> getKpis() {
        return ResponseEntity.ok(subscriptionService.getKpis());
    }

    @PostMapping("/manual")
    @PreAuthorize("hasAuthority('subscriptions:manage') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerSubscriptionDto> createManual(
        @Valid @RequestBody CreateManualSubscriptionRequest req,
        org.springframework.security.core.Authentication authentication
    ) {
        boolean hasAssignWithoutPayment = authentication != null && authentication.getAuthorities().stream()
            .anyMatch(a -> "subscriptions:assign_without_payment".equals(a.getAuthority())
                || "ROLE_ADMIN_TENANT".equals(a.getAuthority())
                || "ROLE_SUPERADMIN".equals(a.getAuthority()));
        return ResponseEntity.status(HttpStatus.CREATED).body(subscriptionService.createManual(req, hasAssignWithoutPayment));
    }

    @PatchMapping("/{subscriptionId}/start-date")
    @PreAuthorize("hasAuthority('subscriptions:manage') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerSubscriptionDto> updateStartDate(
        @PathVariable UUID subscriptionId,
        @Valid @RequestBody UpdateStartDateRequest req
    ) {
        return ResponseEntity.ok(subscriptionService.rescheduleStartDate(subscriptionId, req.startDate()));
    }

    @PostMapping("/{subscriptionId}/freeze")
    @PreAuthorize("hasAuthority('subscriptions:freeze') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerSubscriptionDto> freeze(
        @PathVariable UUID subscriptionId,
        @Valid @RequestBody FreezeSubscriptionRequest req
    ) {
        return ResponseEntity.ok(subscriptionService.freeze(subscriptionId, req));
    }

    @PostMapping("/{subscriptionId}/unfreeze")
    @PreAuthorize("hasAuthority('subscriptions:freeze') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerSubscriptionDto> unfreeze(@PathVariable UUID subscriptionId) {
        return ResponseEntity.ok(subscriptionService.unfreeze(subscriptionId));
    }

    @PostMapping("/{subscriptionId}/cancel")
    @PreAuthorize("hasAuthority('subscriptions:manage') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerSubscriptionDto> cancel(
        @PathVariable UUID subscriptionId,
        @Valid @RequestBody CancelSubscriptionRequest req
    ) {
        TenantContext ctx = TenantContextHolder.getContext().orElse(null);
        boolean hasCancelUsed = ctx != null && (
            "ADMIN_TENANT".equalsIgnoreCase(ctx.role())
                || "SUPERADMIN".equalsIgnoreCase(ctx.role())
                || (ctx.permissions() != null && ctx.permissions().contains("subscriptions:cancel_used"))
        );
        return ResponseEntity.ok(subscriptionService.cancel(subscriptionId, req, hasCancelUsed));
    }
}
