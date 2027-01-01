package com.restaurant.app.modules.inventory.internal.warehouse.infrastructure;

import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseService;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.StoredProduct;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferLine;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/warehouses")
class WarehouseController {

    private static final String CAN_SEE =
        "hasAnyAuthority('inventory:read', 'inventory:transfer', 'inventory:warehouses_manage')";

    private final WarehouseService service;
    private final BranchPublicApi branches;

    WarehouseController(WarehouseService service, BranchPublicApi branches) {
        this.service = service;
        this.branches = branches;
    }

    record WarehouseView(UUID id, UUID branchId, String name, WarehouseType type, boolean defaultSalesPoint, boolean active) {
        static WarehouseView of(Warehouse w) {
            return new WarehouseView(w.id(), w.branchId(), w.name(), w.type(), w.defaultSalesPoint(), w.active());
        }
    }

    record CreateWarehouseRequest(@NotBlank @Size(max = 80) String name, @NotNull WarehouseType type) {
    }

    record UpdateWarehouseRequest(@NotBlank @Size(max = 80) String name, boolean active) {
    }

    record TransferLineRequest(@NotNull UUID inventoryItemId, @NotNull @Positive BigDecimal quantity) {
    }

    record TransferRequest(
        UUID clientTransferId,
        @NotNull UUID sourceWarehouseId,
        @NotNull UUID destinationWarehouseId,
        @NotEmpty List<@Valid TransferLineRequest> lines,
        @Size(max = 500) String notes
    ) {
    }

    @GetMapping
    @PreAuthorize(CAN_SEE)
    public List<WarehouseView> list(@RequestParam(value = "branchId", required = false) UUID branchId) {
        return service.list(TenantContextHolder.getRequiredTenantId(), branchOrSession(branchId)).stream()
            .map(WarehouseView::of)
            .toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('inventory:warehouses_manage')")
    public ResponseEntity<WarehouseView> create(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody CreateWarehouseRequest request
    ) {
        Warehouse created = service.create(
            TenantContextHolder.getRequiredTenantId(), branchOrSession(branchId), request.name(), request.type());
        return ResponseEntity.status(HttpStatus.CREATED).body(WarehouseView.of(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('inventory:warehouses_manage')")
    public WarehouseView update(@PathVariable UUID id, @Valid @RequestBody UpdateWarehouseRequest request) {
        return WarehouseView.of(
            service.update(TenantContextHolder.getRequiredTenantId(), id, request.name(), request.active()));
    }

    @GetMapping("/{id}/stock")
    @PreAuthorize(CAN_SEE)
    public List<StoredProduct> stock(@PathVariable UUID id) {
        return service.productsIn(TenantContextHolder.getRequiredTenantId(), id);
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasAuthority('inventory:transfer')")
    public ResponseEntity<Void> transfer(@Valid @RequestBody TransferRequest request) {
        service.transfer(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            request.clientTransferId(),
            request.sourceWarehouseId(),
            request.destinationWarehouseId(),
            request.lines().stream().map(l -> new TransferLine(l.inventoryItemId(), l.quantity())).toList(),
            request.notes()
        );
        return ResponseEntity.ok().build();
    }

    private UUID branchOrSession(UUID branchId) {
        UUID effective = branchId != null ? branchId : TenantContextHolder.getBranchId();
        if (effective == null) {
            throw new ValidationException("Indica la sucursal");
        }
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        if (branches.findBranchById(effective).filter(b -> tenantId.equals(b.tenantId())).isEmpty()) {
            throw new EntityNotFoundException("Sucursal", effective);
        }
        return effective;
    }
}
