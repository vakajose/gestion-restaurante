package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.application.CashShiftStore;
import com.restaurant.app.modules.finance.internal.application.PagedResult;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.ShiftStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class CashShiftJpaStore implements CashShiftStore {

    static final Sort LAST_CLOSED_FIRST = Sort.by(Sort.Direction.DESC, "closedAt").and(Sort.by("id"));

    private static final String OPEN = ShiftStatus.OPEN.name();

    private final CashShiftRepository repository;

    CashShiftJpaStore(CashShiftRepository repository) {
        this.repository = repository;
    }

    @Override
    public CashShift save(CashShift shift) {
        CashShiftEntity entity = shift.id() == null
            ? new CashShiftEntity()
            : repository.findById(shift.id()).orElseThrow();
        entity.copyFrom(shift.snapshot());
        return repository.save(entity).toDomain();
    }

    @Override
    public Optional<CashShift> find(UUID tenantId, UUID shiftId) {
        return repository.findByIdAndTenantId(shiftId, tenantId).map(CashShiftEntity::toDomain);
    }

    @Override
    public Optional<CashShift> findSingleOpen(UUID tenantId, UUID branchId) {
        return repository.findByTenantIdAndBranchIdAndStatus(tenantId, branchId, OPEN).map(CashShiftEntity::toDomain);
    }

    @Override
    public Optional<CashShift> findSingleOpenOf(UUID tenantId, UUID branchId, UUID openedBy) {
        return repository.findByTenantIdAndBranchIdAndOpenedByAndStatus(tenantId, branchId, openedBy, OPEN)
            .map(CashShiftEntity::toDomain);
    }

    @Override
    public Optional<CashShift> findLatestOpen(UUID tenantId, UUID branchId) {
        return repository.findFirstByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(tenantId, branchId, OPEN)
            .map(CashShiftEntity::toDomain);
    }

    @Override
    public Optional<CashShift> findLatestOpenOf(UUID tenantId, UUID branchId, UUID openedBy) {
        return repository
            .findFirstByTenantIdAndBranchIdAndOpenedByAndStatusOrderByOpenedAtDesc(tenantId, branchId, openedBy, OPEN)
            .map(CashShiftEntity::toDomain);
    }

    @Override
    public List<CashShift> listOpen(UUID tenantId, UUID branchId) {
        return toDomain(repository.findByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(tenantId, branchId, OPEN));
    }

    @Override
    public List<CashShift> list(UUID tenantId, UUID branchId) {
        return toDomain(branchId != null
            ? repository.findByTenantIdAndBranchIdOrderByOpenedAtDesc(tenantId, branchId)
            : repository.findByTenantIdOrderByOpenedAtDesc(tenantId));
    }

    @Override
    public List<CashShift> search(HistoryFilter filter) {
        PageRequest page = PageRequest.of(0, filter.limit(), Sort.by(Sort.Direction.DESC, "openedAt"));
        return toDomain(repository.findAll(matching(filter), page).getContent());
    }

    private static Specification<CashShiftEntity> matching(HistoryFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), filter.tenantId()));
            if (filter.branchId() != null) {
                predicates.add(cb.equal(root.get("branchId"), filter.branchId()));
            }
            if (filter.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("openedAt"), filter.from()));
            }
            if (filter.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("openedAt"), filter.to()));
            }
            if (filter.operatedBy() != null) {
                predicates.add(operatedBy(root, cb, filter.operatedBy()));
            }
            if (filter.openedBy() != null) {
                predicates.add(cb.equal(root.get("openedBy"), filter.openedBy()));
            }
            if (filter.status() != null) {
                predicates.add(cb.equal(root.get("status"), filter.status()));
            }
            if (filter.discrepancy() != null) {
                predicates.add(hasDiscrepancy(root, cb, filter.discrepancy()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** Un tipo desconocido solo exige que el turno tenga arqueo. */
    private static Predicate hasDiscrepancy(Root<CashShiftEntity> root, CriteriaBuilder cb, String type) {
        Predicate counted = cb.isNotNull(root.get("difference"));
        return switch (type) {
            case "CUADRADO" -> cb.and(counted, cb.equal(root.get("difference"), BigDecimal.ZERO));
            case "SOBRANTE" -> cb.and(counted, cb.greaterThan(root.get("difference"), BigDecimal.ZERO));
            case "FALTANTE" -> cb.and(counted, cb.lessThan(root.get("difference"), BigDecimal.ZERO));
            default -> counted;
        };
    }

    @Override
    public PagedResult<CashShift> listClosedOperatedBy(UUID tenantId, UUID userId, int page, int size) {
        Specification<CashShiftEntity> closedByUser = (root, query, cb) -> cb.and(
            cb.equal(root.get("tenantId"), tenantId),
            cb.notEqual(root.get("status"), OPEN),
            operatedBy(root, cb, userId)
        );
        Page<CashShiftEntity> found = repository.findAll(closedByUser, PageRequest.of(page, size, LAST_CLOSED_FIRST));
        return new PagedResult<>(toDomain(found.getContent()), page, size, found.getTotalElements());
    }

    private static Predicate operatedBy(Root<CashShiftEntity> root, CriteriaBuilder cb, UUID userId) {
        return cb.or(cb.equal(root.get("openedBy"), userId), cb.equal(root.get("closedBy"), userId));
    }

    @Override
    public List<CashShift> listByServiceSession(UUID tenantId, UUID sessionId) {
        return toDomain(repository.findByTenantIdAndServiceSessionIdOrderByOpenedAtDesc(tenantId, sessionId));
    }

    @Override
    public List<CashShift> listByServiceSessions(UUID tenantId, UUID branchId, Collection<UUID> sessionIds) {
        return toDomain(repository.findByTenantIdAndBranchIdAndServiceSessionIdInOrderByOpenedAtDesc(
            tenantId, branchId, sessionIds
        ));
    }

    @Override
    public boolean hasOpenInServiceSession(UUID tenantId, UUID sessionId) {
        return repository.existsByTenantIdAndServiceSessionIdAndStatus(tenantId, sessionId, OPEN);
    }

    private static List<CashShift> toDomain(List<CashShiftEntity> entities) {
        return entities.stream().map(CashShiftEntity::toDomain).toList();
    }
}
