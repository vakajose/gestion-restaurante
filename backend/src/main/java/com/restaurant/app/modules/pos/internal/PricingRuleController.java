package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.pos.api.CreatePricingRuleRequest;
import com.restaurant.app.modules.pos.api.EvaluatePricingRequest;
import com.restaurant.app.modules.pos.api.PricingEvaluationResultDto;
import com.restaurant.app.modules.pos.api.PricingRuleDto;
import com.restaurant.app.modules.pos.api.UpdatePricingRuleRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
@RequestMapping("/api/v1/pos/pricing-rules")
public class PricingRuleController {

    private final PricingRuleService pricingRuleService;

    public PricingRuleController(PricingRuleService pricingRuleService) {
        this.pricingRuleService = pricingRuleService;
    }

    record UpdateRuleStatusRequest(@NotNull Boolean isActive) {
    }

    private UUID currentTenantId() {
        return TenantContextHolder.getTenantId();
    }

    @GetMapping
    @PreAuthorize("hasAuthority('pos:access') or hasAuthority('catalog:read') or hasAuthority('settings:read') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<List<PricingRuleDto>> getRules(
        @RequestParam(name = "branchId", required = false) UUID branchId
    ) {
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        return ResponseEntity.ok(pricingRuleService.getRules(currentTenantId(), effectiveBranchId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('pos:access') or hasAuthority('catalog:read') or hasAuthority('settings:read') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<PricingRuleDto> getRuleById(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(pricingRuleService.getRuleById(currentTenantId(), id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('catalog:write') or hasAuthority('settings:write') or hasAuthority('pos:price_override') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<PricingRuleDto> createRule(@Valid @RequestBody CreatePricingRuleRequest request) {
        PricingRuleDto created = pricingRuleService.createRule(currentTenantId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('catalog:write') or hasAuthority('settings:write') or hasAuthority('pos:price_override') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<PricingRuleDto> updateRule(
        @PathVariable("id") UUID id,
        @Valid @RequestBody UpdatePricingRuleRequest request
    ) {
        return ResponseEntity.ok(pricingRuleService.updateRule(currentTenantId(), id, request));
    }

    @GetMapping("/{id}/lifecycle-impact")
    @PreAuthorize("hasAuthority('pos:access') or hasAuthority('catalog:read') or hasAuthority('settings:read') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> getLifecycleImpact(
        @PathVariable("id") UUID id,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(pricingRuleService.evaluateImpact(currentTenantId(), id, action));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('pricing:delete') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<Void> deleteRule(@PathVariable("id") UUID id) {
        pricingRuleService.deleteRule(currentTenantId(), id, TenantContextHolder.getUserId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('catalog:write') or hasAuthority('settings:write') or hasAuthority('pos:price_override') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<PricingRuleDto> updateStatus(
        @PathVariable("id") UUID id,
        @Valid @RequestBody UpdateRuleStatusRequest request
    ) {
        return ResponseEntity.ok(pricingRuleService.updateStatus(currentTenantId(), id, Boolean.TRUE.equals(request.isActive())));
    }

    @PatchMapping("/{id}/toggle-active")
    @PreAuthorize("hasAuthority('catalog:write') or hasAuthority('settings:write') or hasAuthority('pos:price_override') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<PricingRuleDto> toggleActive(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(pricingRuleService.toggleActive(currentTenantId(), id));
    }

    @PostMapping("/evaluate")
    @PreAuthorize("hasAuthority('pos:access') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<PricingEvaluationResultDto> evaluateRules(@RequestBody EvaluatePricingRequest request) {
        UUID effectiveBranchId = request.branchId() != null ? request.branchId() : TenantContextHolder.getBranchId();
        return ResponseEntity.ok(pricingRuleService.evaluateRules(currentTenantId(), effectiveBranchId, request));
    }
}
