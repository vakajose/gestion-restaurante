package com.restaurant.app.modules.customers.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.customers.api.CreateCustomerRequest;
import com.restaurant.app.modules.customers.api.CustomerDirectoryItemDto;
import com.restaurant.app.modules.customers.api.CustomerDto;
import com.restaurant.app.modules.customers.api.CustomerStatus;
import com.restaurant.app.modules.customers.api.UpdateCustomerRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/customers")
class CustomerController {

    private final CustomerServiceImpl customerService;

    CustomerController(CustomerServiceImpl customerService) {
        this.customerService = customerService;
    }

    record UpdateCustomerStatusRequest(@NotNull CustomerStatus status) {
    }

    @GetMapping
    @PreAuthorize("hasAuthority('customers:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Page<CustomerDto>> searchCustomers(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) CustomerStatus status,
        @RequestParam(required = false) UUID branchId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        return ResponseEntity.ok(customerService.search(q, status, branchId, PageRequest.of(safePage, safeSize)));
    }

    @GetMapping("/directory")
    @PreAuthorize("hasAnyAuthority('customers:read', 'pos:access', 'access:checkin', 'access:checkin_kiosk') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CustomerDirectoryItemDto>> listActiveDirectory() {
        UUID tenantId = TenantContextHolder.getTenantId();
        return ResponseEntity.ok(customerService.listActiveDirectory(tenantId));
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("hasAuthority('customers:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerDto> getById(@PathVariable UUID customerId) {
        return ResponseEntity.ok(customerService.getById(customerId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('customers:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerDto> create(@Valid @RequestBody CreateCustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.create(request));
    }

    @PutMapping("/{customerId}")
    @PreAuthorize("hasAuthority('customers:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerDto> update(
        @PathVariable UUID customerId,
        @Valid @RequestBody UpdateCustomerRequest request
    ) {
        return ResponseEntity.ok(customerService.update(customerId, request));
    }

    @GetMapping("/{customerId}/lifecycle-impact")
    @PreAuthorize("hasAuthority('customers:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> getLifecycleImpact(
        @PathVariable UUID customerId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(customerService.evaluateImpact(customerId, action));
    }

    @PatchMapping("/{customerId}/status")
    @PreAuthorize("hasAuthority('customers:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerDto> updateStatus(
        @PathVariable UUID customerId,
        @Valid @RequestBody UpdateCustomerStatusRequest request
    ) {
        return ResponseEntity.ok(customerService.updateStatus(customerId, request.status()));
    }

    @DeleteMapping("/{customerId}")
    @PreAuthorize("hasAuthority('customers:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> deleteCustomer(
        @PathVariable UUID customerId,
        @RequestBody(required = false) LifecycleExecutionRequest execution
    ) {
        customerService.deleteCustomer(customerId, execution);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{customerId}/photo")
    @PreAuthorize("hasAuthority('customers:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CustomerDto> uploadPhoto(
        @PathVariable UUID customerId,
        @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(customerService.uploadPhoto(customerId, file));
    }
}
