package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.BranchChangedEvent;
import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleBlockerDto;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.company.api.CreateBranchRequest;
import com.restaurant.app.modules.company.api.UpdateBranchRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class BranchServiceImpl implements BranchPublicApi {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";
    private static final String DEFAULT_CURRENCY = "BOB";

    private final BranchRepository branchRepository;
    private final TenantEntitlementService tenantEntitlementService;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider;

    BranchServiceImpl(BranchRepository branchRepository, TenantEntitlementService tenantEntitlementService) {
        this(branchRepository, tenantEntitlementService, null, null);
    }

    BranchServiceImpl(
        BranchRepository branchRepository,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this(branchRepository, tenantEntitlementService, eventPublisherProvider, null);
    }

    @Autowired
    BranchServiceImpl(
        BranchRepository branchRepository,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider
    ) {
        this.branchRepository = branchRepository;
        this.tenantEntitlementService = tenantEntitlementService;
        this.eventPublisherProvider = eventPublisherProvider;
        this.contributorsProvider = contributorsProvider;
    }

    private void publishBranchChanged(UUID tenantId, UUID branchId) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new BranchChangedEvent(tenantId, branchId));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countBranchesByTenant(UUID tenantId, boolean activeOnly) {
        return activeOnly
            ? branchRepository.countByTenantIdAndIsActiveTrue(tenantId)
            : branchRepository.countByTenantId(tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchDto> getBranchesByTenant(UUID tenantId) {
        return branchRepository.findByTenantId(tenantId).stream()
            .map(BranchDto::fromEntity)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BranchDto getBranchById(UUID tenantId, UUID branchId) {
        Branch branch = branchRepository.findByTenantIdAndId(tenantId, branchId)
            .orElseThrow(() -> new EntityNotFoundException("Sucursal", branchId));
        return BranchDto.fromEntity(branch);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BranchDto> findBranchById(UUID branchId) {
        return branchRepository.findById(branchId).map(BranchDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BranchDto> findBranchById(UUID tenantId, UUID branchId) {
        return branchRepository.findByTenantIdAndId(tenantId, branchId).map(BranchDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public String getBranchTimezone(UUID branchId) {
        return branchRepository.findById(branchId)
            .map(Branch::getTimezone)
            .filter(tz -> tz != null && !tz.isBlank())
            .orElse("America/La_Paz");
    }

    @Override
    @Transactional
    public BranchDto createBranch(UUID tenantId, CreateBranchRequest request) {
        long activeBranches = branchRepository.countByTenantIdAndIsActiveTrue(tenantId);
        tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.BRANCHES, activeBranches + 1);

        String name = request.name().trim();
        branchRepository.findByTenantIdAndName(tenantId, name).ifPresent(b -> {
            throw new ResourceConflictException("Ya existe una sucursal con el nombre '" + name + "' en esta empresa.");
        });

        String timezone = validateTimezone(request.timezone());
        String currency = (request.currency() != null && !request.currency().isBlank())
            ? request.currency().trim().toUpperCase()
            : DEFAULT_CURRENCY;

        Branch branch = new Branch(tenantId, name, timezone);
        branch.setAddress(request.address() != null ? request.address().trim() : null);
        branch.setLatitude(request.latitude());
        branch.setLongitude(request.longitude());
        branch.setPhone(request.phone() != null ? request.phone().trim() : null);
        branch.setCurrency(currency);

        Branch saved = branchRepository.save(branch);
        publishBranchChanged(tenantId, saved.getId());
        return BranchDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public BranchDto updateBranch(UUID tenantId, UUID branchId, UpdateBranchRequest request) {
        Branch branch = branchRepository.findByTenantIdAndId(tenantId, branchId)
            .orElseThrow(() -> new EntityNotFoundException("Sucursal", branchId));

        String name = request.name().trim();
        branchRepository.findByTenantIdAndName(tenantId, name).ifPresent(other -> {
            if (!other.getId().equals(branchId)) {
                throw new ResourceConflictException("Ya existe otra sucursal con el nombre '" + name + "' en esta empresa.");
            }
        });

        String timezone = validateTimezone(request.timezone());

        branch.setName(name);
        branch.setAddress(request.address() != null ? request.address().trim() : null);
        if (request.latitude() != null) {
            branch.setLatitude(request.latitude());
        }
        if (request.longitude() != null) {
            branch.setLongitude(request.longitude());
        }
        branch.setPhone(request.phone() != null ? request.phone().trim() : null);
        if (request.currency() != null && !request.currency().isBlank()) {
            branch.setCurrency(request.currency().trim().toUpperCase());
        }
        branch.setTimezone(timezone);
        if (request.isActive() != null) {
            if (!branch.isActive() && Boolean.TRUE.equals(request.isActive())) {
                long activeBranches = branchRepository.countByTenantIdAndIsActiveTrue(tenantId);
                tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.BRANCHES, activeBranches + 1);
            }
            branch.setActive(request.isActive());
        }

        Branch updated = branchRepository.save(branch);
        publishBranchChanged(tenantId, updated.getId());
        return BranchDto.fromEntity(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateBranchDisableImpact(UUID tenantId, UUID branchId) {
        Branch branch = branchRepository.findByTenantIdAndId(tenantId, branchId)
            .orElseThrow(() -> new EntityNotFoundException("Sucursal", branchId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.BRANCH,
            branch.getId(),
            branch.getName(),
            LifecycleAction.DISABLE
        );

        if (branch.isActive() && branchRepository.countByTenantIdAndIsActiveTrue(tenantId) <= 1) {
            acc.addBlocker(
                "LAST_ACTIVE_BRANCH",
                "No se puede deshabilitar la última sucursal activa de la empresa."
            );
        }

        List<LifecycleDependencyContributor> contributors = contributorsProvider != null
            ? contributorsProvider.getIfAvailable(List::of)
            : List.of();
        for (LifecycleDependencyContributor contributor : contributors) {
            contributor.contributeImpact(tenantId, LifecycleEntityType.BRANCH, branchId, LifecycleAction.DISABLE, acc);
        }

        return acc.build();
    }

    @Override
    @Transactional
    public BranchDto toggleBranchStatus(UUID tenantId, UUID branchId, boolean isActive) {
        Branch branch = branchRepository.findByTenantIdAndId(tenantId, branchId)
            .orElseThrow(() -> new EntityNotFoundException("Sucursal", branchId));

        if (!isActive && branch.isActive()) {
            LifecycleImpactDto impact = evaluateBranchDisableImpact(tenantId, branchId);
            if (!impact.canProceed()) {
                String msg = impact.blockers().stream()
                    .map(LifecycleBlockerDto::message)
                    .collect(Collectors.joining(" "));
                throw new BusinessRuleException(msg);
            }
        } else if (!branch.isActive() && isActive) {
            long activeBranches = branchRepository.countByTenantIdAndIsActiveTrue(tenantId);
            tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.BRANCHES, activeBranches + 1);
        }

        branch.setActive(isActive);
        Branch updated = branchRepository.save(branch);
        publishBranchChanged(tenantId, updated.getId());
        return BranchDto.fromEntity(updated);
    }

    private String validateTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return DEFAULT_TIMEZONE;
        }
        try {
            ZoneId.of(timezone.trim());
            return timezone.trim();
        } catch (Exception e) {
            throw new ValidationException("Zona horaria IANA inválida: " + timezone + ". Debe ser un identificador válido como 'America/La_Paz'.");
        }
    }
}
