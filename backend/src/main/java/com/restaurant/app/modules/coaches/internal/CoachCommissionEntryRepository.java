package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.modules.coaches.api.CommissionSettlementStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CoachCommissionEntryRepository extends JpaRepository<CoachCommissionEntry, UUID>, JpaSpecificationExecutor<CoachCommissionEntry> {

    Optional<CoachCommissionEntry> findByIdAndTenantId(UUID id, UUID tenantId);

    List<CoachCommissionEntry> findByTenantIdAndIdIn(UUID tenantId, List<UUID> ids);

    long countByTenantIdAndCoachIdAndSettlementStatus(UUID tenantId, UUID coachId, CommissionSettlementStatus settlementStatus);

    default List<CoachCommissionEntry> searchEntries(
        UUID tenantId,
        UUID branchId,
        UUID coachId,
        CommissionSettlementStatus status,
        LocalDate from,
        LocalDate to
    ) {
        Specification<CoachCommissionEntry> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }
            if (coachId != null) {
                predicates.add(cb.equal(root.get("coachId"), coachId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("settlementStatus"), status));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("entryDate"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("entryDate"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return findAll(spec, Sort.by(Sort.Direction.DESC, "entryDate").and(Sort.by(Sort.Direction.DESC, "createdAt")));
    }
}
