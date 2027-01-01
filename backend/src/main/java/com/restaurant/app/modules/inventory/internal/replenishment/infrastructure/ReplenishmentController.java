package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.internal.replenishment.application.ReplenishmentService;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.ReplenishmentRun;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reposición del mostrador: nombres y cantidades, sin costos. */
@RestController
@RequestMapping("/api/v1/inventory/replenishment")
class ReplenishmentController {

    private static final String CAN_REPLENISH =
        "hasAnyAuthority('finance:shifts_supervisor', 'inventory:transfer') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')";
    private static final String CAN_SEE_CONFIG =
        "hasAnyAuthority('inventory:read', 'inventory:transfer', 'inventory:warehouses_manage')";

    record PreviewLine(
        UUID itemId, String code, String name, String unit,
        BigDecimal onCounter, BigDecimal target, BigDecimal available, BigDecimal toMove, boolean insufficient
    ) {}

    record PreviewCounter(UUID counterId, String name, List<PreviewLine> lines) {}

    record Preview(String mode, int summaryThreshold, List<PreviewCounter> counters) {}

    record ConfigLine(
        UUID itemId, String code, String name, String unit,
        BigDecimal target, BigDecimal onCounter, BigDecimal inStorage
    ) {}

    record Config(boolean saved, List<ConfigLine> lines) {}

    record Target(@NotNull UUID itemId, BigDecimal target) {}

    record SaveConfig(@NotNull UUID counterId, @NotNull List<@Valid Target> lines) {}

    record Decision(@NotNull UUID branchId, boolean skip) {}

    record Run(String status, String decidedByName, Instant decidedAt, int products, BigDecimal units) {}

    private final ReplenishmentService replenishment;
    private final BranchPublicApi branches;
    private final UserPublicApi users;

    ReplenishmentController(ReplenishmentService replenishment, BranchPublicApi branches, UserPublicApi users) {
        this.replenishment = replenishment;
        this.branches = branches;
        this.users = users;
    }

    @GetMapping("/preview")
    @PreAuthorize(CAN_REPLENISH)
    Preview preview(@RequestParam("branchId") UUID branchId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        requireBranch(tenantId, branchId);
        ReplenishmentService.Preview preview = replenishment.preview(tenantId, branchId);
        return new Preview(
            preview.mode().name(),
            preview.summaryThreshold(),
            preview.counters().stream()
                .map(counter -> new PreviewCounter(
                    counter.counterId(),
                    counter.name(),
                    counter.lines().stream()
                        .map(line -> new PreviewLine(
                            line.product().id(), line.product().code(), line.product().name(), line.product().unit(),
                            line.plan().onCounter(), line.plan().target(), line.plan().available(),
                            line.plan().toMove(), line.plan().isShort()))
                        .toList()))
                .toList());
    }

    @GetMapping("/config")
    @PreAuthorize(CAN_SEE_CONFIG)
    Config config(@RequestParam("counterId") UUID counterId) {
        ReplenishmentService.Config config =
            replenishment.config(TenantContextHolder.getRequiredTenantId(), counterId);
        return new Config(config.saved(), config.lines().stream()
            .map(line -> new ConfigLine(
                line.product().id(), line.product().code(), line.product().name(), line.product().unit(),
                line.target(), line.onCounter(), line.inStorage()))
            .toList());
    }

    @PutMapping("/config")
    @PreAuthorize("hasAuthority('inventory:warehouses_manage')")
    Config save(@Valid @RequestBody SaveConfig request) {
        Map<UUID, BigDecimal> targets = new LinkedHashMap<>();
        request.lines().forEach(line -> targets.put(line.itemId(), line.target()));
        replenishment.saveConfig(TenantContextHolder.getRequiredTenantId(), request.counterId(), targets);
        return config(request.counterId());
    }

    @GetMapping("/sessions/{sessionId}")
    @PreAuthorize(CAN_REPLENISH)
    Run run(@PathVariable UUID sessionId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return replenishment.runOf(tenantId, sessionId)
            .map(this::toRun)
            .orElseGet(() -> new Run("PENDING", null, null, 0, BigDecimal.ZERO));
    }

    @PostMapping("/sessions/{sessionId}")
    @PreAuthorize(CAN_REPLENISH)
    Run decide(@PathVariable UUID sessionId, @Valid @RequestBody Decision decision) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID userId = TenantContextHolder.getUserId();
        requireBranch(tenantId, decision.branchId());
        return toRun(decision.skip()
            ? replenishment.skip(tenantId, decision.branchId(), sessionId, userId)
            : replenishment.confirm(tenantId, decision.branchId(), sessionId, userId));
    }

    private Run toRun(ReplenishmentRun run) {
        String name = users.findUserSummary(run.decidedBy())
            .map(user -> user.fullName() != null && !user.fullName().isBlank() ? user.fullName() : user.username())
            .orElse(null);
        return new Run(run.status().name(), name, run.decidedAt(), run.products(), run.units());
    }

    private void requireBranch(UUID tenantId, UUID branchId) {
        if (branches.findBranchById(branchId).filter(b -> tenantId.equals(b.tenantId())).isEmpty()) {
            throw new EntityNotFoundException("Sucursal", branchId);
        }
    }
}
